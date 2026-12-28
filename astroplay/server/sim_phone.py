"""Fake phone for testing the PC app without the Android app.

    python sim_phone.py "astroplay://192.168.1.5:8765?k=CODE&u=8766" [--udp] [--seconds 8]

Open joy.cpl (Game Controllers) -> Properties to watch the virtual Xbox 360 pad move.
"""
from __future__ import annotations

import argparse
import json
import math
import socket
import threading
import time
from urllib.parse import parse_qs, urlparse

from websockets.sync.client import connect

from astroplay.protocol import (MSG_PONG, MSG_RUMBLE, PROTOCOL_VERSION, Btn, PadState, pack_ping, pack_state, parse_ping)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("uri")
    ap.add_argument("--udp", action="store_true")
    ap.add_argument("--seconds", type=float, default=8)
    ap.add_argument("--hz", type=int, default=120)
    ap.add_argument("--name", default="Sim phone")
    a = ap.parse_args()

    u = urlparse(a.uri)
    q = parse_qs(u.query)
    host, port, token, udp_port = u.hostname, u.port, q["k"][0], int(q.get("u", ["8766"])[0])

    with connect(f"ws://{host}:{port}", compression=None, open_timeout=5) as ws:
        ws.send(json.dumps({"t": "hello", "v": PROTOCOL_VERSION, "token": token, "name": a.name}))
        w = json.loads(ws.recv(timeout=5))
        if w.get("t") != "welcome":
            print("Rejected:", w)
            return 1
        sid = w["session"]
        print(f"Connected as pad {w['pad']} (session {sid:#x}) via {'UDP' if a.udp else 'WebSocket'}")
        rtts: list[float] = []

        def reader():
            try:
                for m in ws:
                    if isinstance(m, bytes) and m:
                        if m[0] == MSG_RUMBLE:
                            print(f"  rumble large={m[1]} small={m[2]}")
                        elif m[0] == MSG_PONG:
                            p = parse_ping(m)
                            if p:
                                rtts.append((time.perf_counter_ns() - p[1]) / 1e6)
            except Exception:
                pass

        threading.Thread(target=reader, daemon=True).start()
        sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM) if a.udp else None
        seq, t0, next_ping = 0, time.perf_counter(), 0.0
        while (t := time.perf_counter() - t0) < a.seconds:
            ang = t * 2 * math.pi / 3
            st = PadState(seq=seq, session=sid, buttons=Btn.A if int(t * 2) % 2 == 0 else Btn.B,
                          lt=int(127 * (1 + math.sin(t * 3))), rt=int(127 * (1 + math.cos(t * 3))),
                          lx=int(32767 * math.cos(ang)), ly=int(32767 * math.sin(ang)),
                          rx=int(32767 * math.sin(ang)), ry=int(32767 * math.cos(ang)))
            (sock.sendto(pack_state(st), (host, udp_port)) if sock else ws.send(pack_state(st)))
            seq = (seq + 1) & 0xFFFF
            if t >= next_ping:
                ws.send(pack_ping(sid, time.perf_counter_ns()))
                if rtts:
                    ws.send(json.dumps({"t": "stats", "rtt": rtts[-1]}))
                next_ping = t + 1
            time.sleep(1 / a.hz)
        ws.send(json.dumps({"t": "bye"}))
        if rtts:
            print(f"Sent {seq} packets; WS round trip ms min/avg/max = {min(rtts):.2f}/{sum(rtts)/len(rtts):.2f}/{max(rtts):.2f}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
