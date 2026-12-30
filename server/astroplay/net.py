"""WebSocket (handshake/rumble/stats/input; the path used over USB) + UDP (input, Wi-Fi)."""
from __future__ import annotations

import asyncio
import hmac
import json
import secrets
import threading
import time
from typing import Callable

from websockets.asyncio.server import serve
from websockets.exceptions import ConnectionClosed

from .protocol import (MSG_PING, MSG_STATE, PROTOCOL_VERSION, PadState, pack_pong, pack_rumble,
                       parse_ping, parse_state, seq_newer)

MAX_PADS = 4
WATCHDOG_TIMEOUT = 0.5   # s without input -> release everything (lost UDP "release" packets can't stick)
EventCb = Callable[[str, object], None]


class Session:
    def __init__(self, sid: int, index: int, ws, remote_ip: str, name: str, loop):
        self.sid, self.index, self.ws, self.remote_ip, self.name, self.loop = sid, index, ws, remote_ip, name, loop
        self.pad = None
        self.last_seq: int | None = None
        self.last_rx = time.monotonic()
        self.since = time.time()
        self.neutral = True
        self.packets = 0
        self.transport = "ws"
        self.rtt: float | None = None
        self.last: PadState | None = None
        self.fg_sub = False
        self.alias = ""
        self._rate_n, self._rate_t, self.pps = 0, time.monotonic(), 0

    @property
    def mode(self) -> str:
        return "usb" if self.remote_ip in ("127.0.0.1", "::1") else "wifi"

    def apply(self, st: PadState, via: str) -> None:
        if self.last_seq is not None and not seq_newer(st.seq, self.last_seq):
            return  # duplicate / out-of-order UDP packet
        self.last_seq, self.last, self.transport = st.seq, st, via
        self.last_rx = time.monotonic()
        self.packets += 1
        self.neutral = False
        self.pad.apply(st)

    def release(self) -> None:
        if not self.neutral and self.pad:
            self.pad.neutral()
        self.neutral, self.last = True, None

    def rumble(self, large: int, small: int) -> None:
        """Thread-safe; invoked from the ViGEm callback thread."""
        try:
            fut = asyncio.run_coroutine_threadsafe(self.ws.send(pack_rumble(large, small)), self.loop)
            fut.add_done_callback(lambda f: f.exception())
        except RuntimeError:
            pass

    def snapshot(self) -> dict:
        now = time.monotonic()
        if now - self._rate_t >= 0.5:
            self.pps = round((self.packets - self._rate_n) / (now - self._rate_t))
            self._rate_n, self._rate_t = self.packets, now
        s = self.last
        return {"id": self.sid, "pad": self.index + 1, "name": self.alias or self.name, "device": self.name, "ip": self.remote_ip,
                "mode": self.mode, "transport": self.transport, "rtt": self.rtt, "pps": self.pps,
                "since": self.since,
                "input": None if s is None else {"b": s.buttons, "lt": s.lt, "rt": s.rt,
                                                 "lx": s.lx, "ly": s.ly, "rx": s.rx, "ry": s.ry}}


class _Udp(asyncio.DatagramProtocol):
    def __init__(self, srv: "GamepadServer"):
        self.srv, self.transport = srv, None

    def connection_made(self, transport):
        self.transport = transport

    def datagram_received(self, data: bytes, addr):
        if not data:
            return
        if data[0] == MSG_STATE:
            st = parse_state(data)
            if st:
                s = self.srv.sessions.get(st.session)
                if s and s.remote_ip == addr[0]:        # session id + source IP must match
                    s.apply(st, "udp")
        elif data[0] == MSG_PING:
            p = parse_ping(data)
            if p:
                s = self.srv.sessions.get(p[0])
                if s and s.remote_ip == addr[0]:
                    self.transport.sendto(pack_pong(*p), addr)


class GamepadServer:
    def __init__(self, ws_port: int, udp_port: int, token: str, pad_factory, on_event: EventCb, host="0.0.0.0", fg=None):
        self.fg = fg
        self.aliases: dict = {}
        self.ws_port, self.udp_port, self.token, self.host = ws_port, udp_port, token, host
        self.pad_factory, self.on_event = pad_factory, on_event
        self.sessions: dict[int, Session] = {}
        self.loop: asyncio.AbstractEventLoop | None = None
        self._thread: threading.Thread | None = None
        self._stop: asyncio.Event | None = None
        self._ready = threading.Event()
        self.error: Exception | None = None

    def start(self) -> None:
        self._thread = threading.Thread(target=lambda: asyncio.run(self._main()), daemon=True, name="net")
        self._thread.start()
        self._ready.wait(5)
        if self.error:
            raise self.error

    def stop(self) -> None:
        if self.loop and self._stop:
            self.loop.call_soon_threadsafe(self._stop.set)
        if self._thread:
            self._thread.join(3)

    def kick(self, sid: int) -> None:
        s = self.sessions.get(sid)
        if s and self.loop:
            asyncio.run_coroutine_threadsafe(s.ws.close(4010, "kicked"), self.loop)

    def rename(self, sid: int, alias: str) -> None:
        s = self.sessions.get(sid)
        if s:
            s.alias = alias.strip()[:30]
            if s.alias:
                self.aliases[s.name] = s.alias
            else:
                self.aliases.pop(s.name, None)

    def rumble_test(self, sid: int) -> None:
        """0.6 s full-strength rumble on the phone (proves the vibration path end to end)."""
        s = self.sessions.get(sid)
        if not (s and self.loop):
            return

        async def run():
            try:
                await s.ws.send(pack_rumble(255, 255))
                await asyncio.sleep(0.6)
                await s.ws.send(pack_rumble(0, 0))
            except Exception:  # noqa: BLE001
                pass
        asyncio.run_coroutine_threadsafe(run(), self.loop)

    def snapshot(self) -> list[dict]:
        return [s.snapshot() for s in sorted(self.sessions.values(), key=lambda s: s.index)]

    async def _main(self) -> None:
        self.loop = asyncio.get_running_loop()
        self._stop = asyncio.Event()
        try:
            udp, _ = await self.loop.create_datagram_endpoint(lambda: _Udp(self), local_addr=(self.host, self.udp_port))
            ws_srv = await serve(self._handler, self.host, self.ws_port, compression=None, max_size=1024,
                                 ping_interval=5, ping_timeout=5)
        except OSError as e:
            self.error = e
            self._ready.set()
            return
        self._ready.set()
        wd = asyncio.create_task(self._watchdog())
        tl = asyncio.create_task(self._tele_loop())
        await self._stop.wait()
        wd.cancel()
        tl.cancel()
        ws_srv.close()
        await ws_srv.wait_closed()
        udp.close()
        for s in list(self.sessions.values()):
            self._drop(s)

    async def _watchdog(self) -> None:
        while True:
            await asyncio.sleep(0.2)
            now = time.monotonic()
            for s in list(self.sessions.values()):
                if not s.neutral and now - s.last_rx > WATCHDOG_TIMEOUT:
                    s.release()

    async def _tele_loop(self) -> None:
        """10 Hz FlightGear telemetry to every phone that subscribed."""
        while True:
            await asyncio.sleep(0.1)
            fg = self.fg
            if not fg or not fg.connected:
                continue
            subs = [s for s in self.sessions.values() if s.fg_sub]
            if not subs:
                continue
            msg = json.dumps({"t": "tele", "d": fg.telemetry()})
            for s in subs:
                try:
                    await s.ws.send(msg)
                except Exception:  # noqa: BLE001
                    pass

    def _drop(self, s: Session) -> None:
        self.sessions.pop(s.sid, None)
        if s.pad:
            s.pad.close()
            s.pad = None

    async def _handler(self, ws) -> None:
        remote_ip = ws.remote_address[0] if ws.remote_address else "?"
        session: Session | None = None
        try:
            try:
                hello = json.loads(await asyncio.wait_for(ws.recv(), 5))
            except (asyncio.TimeoutError, ValueError, TypeError):
                await ws.close(4000, "bad hello")
                return
            if not isinstance(hello, dict) or hello.get("t") != "hello":
                await ws.close(4000, "bad hello")
                return
            if hello.get("v") != PROTOCOL_VERSION:
                await ws.close(4002, "protocol version mismatch")
                return
            if not hmac.compare_digest(str(hello.get("token", "")).encode(), self.token.encode()):
                self.on_event("log", f"Rejected {remote_ip}: wrong pairing code")
                await ws.close(4001, "bad token")
                return
            if len(self.sessions) >= MAX_PADS:
                await ws.close(4003, "too many controllers")
                return

            sid = secrets.randbits(32) or 1
            while sid in self.sessions:
                sid = secrets.randbits(32) or 1
            used = {s.index for s in self.sessions.values()}
            index = next(i for i in range(MAX_PADS) if i not in used)
            name = str(hello.get("name", "Phone"))[:40]

            session = Session(sid, index, ws, remote_ip, name, self.loop)
            try:
                session.pad = self.pad_factory(session.rumble)
            except Exception as e:  # noqa: BLE001  (ViGEmBus missing, etc.)
                self.on_event("log", f"Cannot create virtual pad: {e}")
                await ws.send(json.dumps({"t": "error", "msg": "virtual pad failed (is ViGEmBus installed?)"}))
                await ws.close(4004, "pad error")
                session = None
                return
            session.alias = str(self.aliases.get(name, ""))
            self.sessions[sid] = session
            await ws.send(json.dumps({"t": "welcome", "v": PROTOCOL_VERSION, "session": sid,
                                      "udp": self.udp_port, "pad": index + 1}))
            self.on_event("log", f"Pad {index + 1} connected: {name} ({remote_ip})")
            self.on_event("clients", None)

            async for msg in ws:
                if isinstance(msg, (bytes, bytearray)):
                    if not msg:
                        continue
                    if msg[0] == MSG_STATE:
                        st = parse_state(bytes(msg))
                        if st:
                            session.apply(st, "ws")
                    elif msg[0] == MSG_PING:
                        p = parse_ping(bytes(msg))
                        if p:
                            await ws.send(pack_pong(*p))
                else:
                    try:
                        m = json.loads(msg)
                    except ValueError:
                        continue
                    if m.get("t") == "bye":
                        break
                    if m.get("t") == "stats" and isinstance(m.get("rtt"), (int, float)):
                        session.rtt = round(float(m["rtt"]), 1)
                    elif m.get("t") == "fg" and self.fg:                 # {"t":"fg","c":"throttle","v":0.8}
                        self.fg.control(str(m.get("c", "")), m.get("v"))
                    elif m.get("t") == "fg_sub":                         # {"t":"fg_sub","on":true}
                        session.fg_sub = bool(m.get("on"))
                    elif m.get("t") == "fg_profile" and self.fg:         # phone asks what it can build
                        await ws.send(json.dumps({"t": "fg_profile", "d": self.fg.public_profile(), "status": self.fg.status()}))
        except ConnectionClosed:
            pass
        finally:
            if session:
                session.release()
                self._drop(session)
                self.on_event("log", f"Pad {session.index + 1} disconnected ({remote_ip})")
                self.on_event("clients", None)
