import socketserver, threading, time, unittest

from astroplay.flightgear import FGBridge


class FakeFG(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True

    def __init__(self, addr):
        self.props = {"/velocities/airspeed-kt": "95.5", "/position/altitude-agl-ft": "1200", "/velocities/vertical-speed-fps": "10",
                      "/engines/engine[0]/running": "true", "/sim/aircraft": "c172p", "/autopilot/settings/heading-bug-deg": "90"}
        self.log = []
        super().__init__(addr, FakeHandler)


class FakeHandler(socketserver.StreamRequestHandler):
    def handle(self):
        for raw in self.rfile:
            parts = raw.decode().strip().split(" ", 2)
            if parts[0] == "get" and len(parts) > 1:
                v = self.server.props.get(parts[1], "0")
                self.wfile.write(f"{parts[1]} = '{v}' (double)\r\n/> ".encode())
            elif parts[0] in ("set", "run"):
                self.server.log.append(" ".join(parts))
                if parts[0] == "set":
                    self.server.props[parts[1]] = parts[2]


class PlanTests(unittest.TestCase):
    def setUp(self):
        self.fg = FGBridge(preset="airliner")

    def test_elevator_inverted(self):               # pull back (+1) must be nose UP = negative in FlightGear
        self.assertEqual(self.fg.plan("elevator", 1.0), [("set", "/controls/flight/elevator -1.0000")])

    def test_throttle_all_engines(self):
        self.assertEqual([a for _, a in self.fg.plan("throttle", 0.5)],
                         ["/controls/engines/engine[0]/throttle 0.5000", "/controls/engines/engine[1]/throttle 0.5000"])

    def test_ga_single_engine(self):
        self.assertEqual(len(FGBridge(preset="ga").plan("mixture", 1.0)), 1)

    def test_toggle_steps_detent(self):
        self.assertEqual(self.fg.plan("gear", True), [("set", "/controls/gear/gear-down 1")])
        self.assertEqual(self.fg.plan("gear", 0), [("set", "/controls/gear/gear-down 0")])
        self.assertEqual(self.fg.plan("flaps_steps", 2)[0][1], "/controls/flight/flaps 0.666")
        self.assertEqual(self.fg.plan("throttle_detent", "TOGA")[0][1], "/controls/engines/engine[0]/throttle 1.0")
        self.assertEqual(self.fg.plan("throttle_detent", "REVERSE")[0][1], "/controls/engines/engine[0]/throttle -0.4")

    def test_knob_wraps_heading(self):
        self.fg._values["/autopilot/settings/heading-bug-deg"] = "358"
        self.assertEqual(self.fg.plan("ap_hdg", 5), [("set", "/autopilot/settings/heading-bug-deg 3.0")])

    def test_symmetric_vs_onesided(self):
        self.assertEqual(self.fg.plan("view_heading", -0.5)[0][1], "/sim/current-view/heading-offset-deg -90.0000")
        self.assertEqual(self.fg.plan("view_fov", 0.5)[0][1], "/sim/current-view/field-of-view 70.0000")

    def test_text_sanitised_and_unknown(self):
        self.assertEqual(self.fg.plan("xpdr", "12;34 set x")[0][1], "/instrumentation/transponder/id-code 1234setx")
        self.assertEqual(self.fg.plan("nope", 1), [])

    def test_profile_paths_are_absolute(self):
        for k, c in self.fg.p["controls"].items():
            for key in ("path", "a", "b"):
                if key in c:
                    self.assertTrue(c[key].startswith("/"), k)
        for k, d in self.fg.p["telemetry"].items():
            self.assertTrue(d["path"].startswith("/"), k)


class LiveTests(unittest.TestCase):
    def test_roundtrip_with_fake_flightgear(self):
        srv = FakeFG(("127.0.0.1", 15401))
        threading.Thread(target=srv.serve_forever, daemon=True).start()
        fg = FGBridge(port=15401, preset="ga")
        fg.start()
        try:
            for _ in range(60):
                if fg.connected and fg.telemetry().get("ias"):
                    break
                time.sleep(0.1)
            self.assertTrue(fg.connected)
            t = fg.telemetry()
            self.assertEqual(t["ias"], 95.5)
            self.assertEqual(t["vs_fpm"], 600.0)            # fps -> fpm
            self.assertIs(t["running"], True)
            self.assertEqual(fg.status()["aircraft"], "c172p")
            self.assertTrue(fg.control("rudder", 0.25))
            self.assertTrue(fg.control("rudder", 0.25))      # duplicate is not re-sent
            fg.control("sim_reset", 1)
            time.sleep(0.3)
            self.assertEqual(srv.log.count("set /controls/flight/rudder 0.2500"), 1)
            self.assertIn("run reset", srv.log)
        finally:
            fg.stop(); srv.shutdown(); srv.server_close()

    def test_not_connected_is_harmless(self):
        fg = FGBridge(port=15999)
        self.assertFalse(fg.control("aileron", 1))
        self.assertEqual(fg.telemetry(), {})


if __name__ == "__main__":
    unittest.main()


class EndToEnd(unittest.TestCase):
    def test_phone_to_flightgear_and_telemetry_back(self):
        import json
        from websockets.sync.client import connect
        from astroplay.net import GamepadServer
        from astroplay.pad import MockPad
        from astroplay.protocol import PROTOCOL_VERSION
        srv = FakeFG(("127.0.0.1", 15402))
        threading.Thread(target=srv.serve_forever, daemon=True).start()
        fg = FGBridge(port=15402, preset="ga"); fg.start()
        gs = GamepadServer(18775, 18776, "tok", MockPad, lambda k, p: None, host="127.0.0.1", fg=fg); gs.start()
        try:
            for _ in range(50):
                if fg.connected:
                    break
                time.sleep(0.1)
            with connect("ws://127.0.0.1:18775", compression=None) as ws:
                ws.send(json.dumps({"t": "hello", "v": PROTOCOL_VERSION, "token": "tok", "name": "phone"}))
                self.assertEqual(json.loads(ws.recv(timeout=3))["t"], "welcome")
                ws.send(json.dumps({"t": "fg_profile"}))
                prof = json.loads(ws.recv(timeout=3))
                self.assertEqual(prof["t"], "fg_profile")
                self.assertIn("throttle", prof["d"]["controls"])
                self.assertNotIn("path", prof["d"]["controls"]["throttle"])      # no property paths leak to the phone
                ws.send(json.dumps({"t": "fg_sub", "on": True}))
                ws.send(json.dumps({"t": "fg", "c": "gear", "v": 1}))
                tele = None
                for _ in range(30):
                    m = json.loads(ws.recv(timeout=3))
                    if m["t"] == "tele" and m["d"].get("ias"):
                        tele = m["d"]; break
                self.assertEqual(tele["ias"], 95.5)
                time.sleep(0.2)
                self.assertIn("set /controls/gear/gear-down 1", srv.log)
        finally:
            gs.stop(); fg.stop(); srv.shutdown(); srv.server_close()
