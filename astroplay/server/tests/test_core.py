import json, time, unittest
from contextlib import ExitStack

from websockets.sync.client import connect

from astroplay.net import GamepadServer
from astroplay.netinfo import pairing_uri, qr_path
from astroplay.pad import MockPad
from astroplay.protocol import (PROTOCOL_VERSION, STATE_SIZE, Btn, PadState, pack_state, parse_state, seq_newer)


class ProtocolTests(unittest.TestCase):
    def test_roundtrip(self):
        s = PadState(seq=65535, session=0xDEADBEEF, buttons=Btn.A | Btn.Y | 0x0002_0000 & 0xFFFF, lt=1, rt=255, lx=-32768, ly=32767, rx=-1, ry=1)
        b = pack_state(s)
        self.assertEqual(len(b), STATE_SIZE)
        r = parse_state(b)
        self.assertEqual((r.seq, r.session, r.lt, r.rt, r.lx, r.ly, r.rx, r.ry), (65535, 0xDEADBEEF, 1, 255, -32768, 32767, -1, 1))

    def test_invalid_button_bits_masked(self):
        b = bytearray(pack_state(PadState(seq=1, session=1)))
        b[8:10] = (0x0800).to_bytes(2, "little")     # undefined bit
        self.assertEqual(parse_state(bytes(b)).buttons, 0)

    def test_seq_wrap(self):
        self.assertTrue(seq_newer(1, 65535))
        self.assertFalse(seq_newer(65535, 1))
        self.assertFalse(seq_newer(5, 5))

    def test_uri_and_qr(self):
        u = pairing_uri("192.168.1.5", 8765, 8766, "abc", "PC 1")
        self.assertTrue(u.startswith("astroplay://192.168.1.5:8765?k=abc&u=8766&n=PC%201"))
        q = qr_path(u)
        self.assertGreater(q["size"], 20)
        self.assertTrue(q["d"].startswith("M"))


class ServerTests(unittest.TestCase):
    def setUp(self):
        self.events = []
        self.srv = GamepadServer(18765, 18766, "secret", MockPad, lambda k, p: self.events.append((k, p)), host="127.0.0.1")
        self.srv.start()

    def tearDown(self):
        self.srv.stop()

    def hello(self, ws, token="secret"):
        ws.send(json.dumps({"t": "hello", "v": PROTOCOL_VERSION, "token": token, "name": "T"}))
        return json.loads(ws.recv(timeout=3))

    def test_handshake_state_and_release(self):
        with connect("ws://127.0.0.1:18765", compression=None) as ws:
            w = self.hello(ws)
            self.assertEqual(w["t"], "welcome")
            ws.send(pack_state(PadState(seq=1, session=w["session"], buttons=Btn.A, rt=200)))
            time.sleep(0.2)
            pad = next(iter(self.srv.sessions.values())).pad
            self.assertEqual((pad.last.buttons, pad.last.rt), (Btn.A, 200))
            time.sleep(0.9)                                   # watchdog: silence -> everything released
            self.assertIsNone(pad.last)

    def test_bad_token_rejected(self):
        with connect("ws://127.0.0.1:18765", compression=None) as ws:
            ws.send(json.dumps({"t": "hello", "v": PROTOCOL_VERSION, "token": "nope", "name": "T"}))
            with self.assertRaises(Exception):
                ws.recv(timeout=3)
        self.assertEqual(len(self.srv.sessions), 0)

    def test_max_four_pads(self):
        with ExitStack() as st:
            for _ in range(4):
                c = st.enter_context(connect("ws://127.0.0.1:18765", compression=None))
                self.assertEqual(self.hello(c)["t"], "welcome")
            c5 = st.enter_context(connect("ws://127.0.0.1:18765", compression=None))
            c5.send(json.dumps({"t": "hello", "v": PROTOCOL_VERSION, "token": "secret", "name": "5"}))
            with self.assertRaises(Exception):
                c5.recv(timeout=3)


if __name__ == "__main__":
    unittest.main()
