"""FlightGear bridge: phone widgets -> FlightGear property tree (telnet "props" server), live telemetry back.

FlightGear must be started with the props server enabled:   fgfs --telnet=5401
Protocol (text, one command per line):  set <path> <value> | get <path> | run <fgcommand>
Replies to `get` look like:             /velocities/airspeed-kt = '95.2' (double)
"""
from __future__ import annotations

import json
import re
import socket
import sys
import threading
import time
from pathlib import Path
from typing import Callable

BASE = Path(getattr(sys, "_MEIPASS", Path(__file__).resolve().parent.parent))
PROFILE = BASE / "astroplay" / "profiles" / "flightgear.json"
_REPLY = re.compile(r"(?:^|\s)(/[A-Za-z_][^\s=]*)\s*=\s*'([^']*)'")   # the "/> " prompt may precede a reply on the same line


def load_profile(path: Path = PROFILE) -> dict:
    return json.loads(path.read_text("utf-8"))


def _num(x, default=0.0) -> float:
    try:
        return float(x)
    except (TypeError, ValueError):
        return default


class FGBridge:
    def __init__(self, host="127.0.0.1", port=5401, preset="ga", enabled=True, log: Callable[[str], None] = lambda s: None,
                 profile: dict | None = None):
        self.p = profile or load_profile()
        self.host, self.port, self.preset, self.enabled, self.log = host, port, preset, enabled, log
        self.connected = False
        self.last_error = ""
        self._sock: socket.socket | None = None
        self._lock = threading.Lock()
        self._values: dict[str, str] = {}        # path -> last value seen (replies) or written
        self._last_sent: dict[str, str] = {}
        self._stop = threading.Event()
        self._threads: list[threading.Thread] = []

    # ------------------------------------------------------------ planning (pure, unit-tested)
    def engines(self) -> int:
        return int(self.p["presets"].get(self.preset, {}).get("engines", 1))

    def _expand(self, path: str, each: bool) -> list[str]:
        if "{n}" not in path:
            return [path]
        n = self.engines() if each else 1
        return [path.replace("{n}", str(i)) for i in range(n)]

    def current(self, path: str) -> float:
        return _num(self._values.get(path), 0.0)

    def plan(self, cid: str, v) -> list[tuple[str, str]]:
        """-> [("set"|"run", "<path> <value>")...]. Unknown control => []."""
        b = self.p["controls"].get(cid)
        if not b:
            return []
        op = b["op"]
        out: list[tuple[str, str]] = []
        each = bool(b.get("each_engine"))
        if op == "axis":
            x = max(-1.0, min(1.0, _num(v)))
            if b.get("invert"):
                x = -x
            if abs(x) < b.get("dz", 0.0):
                x = 0.0
            lo, hi = b["lo"], b["hi"]
            # symmetric range (-n..n): phone sends -1..1.  One-sided range: phone sends 0..1.
            val = x * hi if lo == -hi else lo + max(0.0, min(1.0, x)) * (hi - lo)
            for p in self._expand(b["path"], each):
                out.append(("set", f"{p} {val:.4f}"))
        elif op == "toggle":
            val = b["on"] if v in (True, 1, "1", "true", "on") or (isinstance(v, (int, float)) and v > 0.5) else b["off"]
            for p in self._expand(b["path"], True):
                out.append(("set", f"{p} {val}"))
        elif op == "steps":
            vals = b["values"]
            i = b["names"].index(v) if isinstance(v, str) and v in b["names"] else int(_num(v))
            val = vals[max(0, min(len(vals) - 1, i))]
            for p in self._expand(b["path"], True):
                out.append(("set", f"{p} {val}"))
        elif op == "knob":                           # v = number of detents turned (+/-)
            p = b["path"]
            cur = self.current(p)
            new = cur + _num(v) * b["step"]
            if b.get("wrap"):
                new = new % (b["hi"] if b["hi"] else 360)
            else:
                new = max(b["lo"], min(b["hi"], new))
            out.append(("set", f"{p} {round(new, 4)}"))
        elif op == "set":
            out.append(("set", f"{b['path']} {b['value']}"))
        elif op == "set_text":
            txt = re.sub(r"[^0-9A-Za-z.]", "", str(v))[:8]
            if txt:
                out.append(("set", f"{b['path']} {txt}"))
        elif op == "swap":
            a, c = b["a"], b["b"]
            out += [("set", f"{a} {self._values.get(c, '0')}"), ("set", f"{c} {self._values.get(a, '0')}")]
        elif op == "run":
            out.append(("run", b["cmd"]))
        return out

    def public_profile(self) -> dict:
        """What the phone needs to build its UI (no property paths)."""
        return {"controls": {k: {"op": c["op"], "label": c.get("label", k), **{x: c[x] for x in ("lo", "hi", "names", "guarded", "step", "wrap") if x in c}}
                             for k, c in self.p["controls"].items()},
                "presets": self.p["presets"], "preset": self.preset}

    # ------------------------------------------------------------ io
    def control(self, cid: str, v) -> bool:
        if not self.enabled or not self.connected:
            return False
        for kind, arg in self.plan(cid, v):
            if kind == "set":
                path, val = arg.split(" ", 1)
                if self._last_sent.get(path) == val:
                    continue
                self._last_sent[path] = val
                self._values[path] = val
            self._send(f"{kind} {arg}")
        return True

    def _send(self, line: str) -> None:
        s = self._sock
        if not s:
            return
        try:
            with self._lock:
                s.sendall((line + "\r\n").encode())
        except OSError:
            self._drop("send failed")

    def telemetry(self) -> dict:
        t = {}
        for k, d in self.p["telemetry"].items():
            raw = self._values.get(d["path"])
            if raw is None:
                continue
            if raw in ("true", "false"):
                t[k] = raw == "true"
            else:
                t[k] = round(_num(raw) * d.get("scale", 1), 3)
        return t

    def status(self) -> dict:
        return {"enabled": self.enabled, "connected": self.connected, "host": self.host, "port": self.port, "preset": self.preset,
                "presets": {k: v["name"] for k, v in self.p["presets"].items()}, "args": " ".join(self.p["launch_args"]),
                "error": self.last_error, "aircraft": self._values.get("/sim/aircraft", "")}

    # ------------------------------------------------------------ connection management
    def start(self) -> None:
        for fn in (self._connect_loop, self._reader_loop, self._poll_loop):
            th = threading.Thread(target=fn, daemon=True, name="fg-" + fn.__name__)
            th.start()
            self._threads.append(th)

    def set_port(self, port: int) -> None:
        if port != self.port:
            self.port = port
            self._drop("port changed")

    def stop(self) -> None:
        self._stop.set()
        self._drop("stopped")

    def _drop(self, why: str) -> None:
        s, self._sock = self._sock, None
        if self.connected:
            self.log(f"FlightGear disconnected ({why})")
        self.connected = False
        if s:
            try:
                s.close()
            except OSError:
                pass

    def _connect_loop(self) -> None:
        while not self._stop.is_set():
            if self.enabled and not self.connected:
                try:
                    s = socket.create_connection((self.host, self.port), timeout=1.5)
                    s.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
                    s.settimeout(None)
                    self._sock, self.connected, self.last_error = s, True, ""
                    self._last_sent.clear()
                    self.log(f"FlightGear connected ({self.host}:{self.port})")
                    self._send("get /sim/aircraft")
                except OSError as e:
                    self.last_error = type(e).__name__
            self._stop.wait(2.0)

    def _reader_loop(self) -> None:
        buf = b""
        while not self._stop.is_set():
            s = self._sock
            if not s:
                buf = b""
                self._stop.wait(0.2)
                continue
            try:
                data = s.recv(4096)
            except OSError:
                data = b""
            if not data:
                self._drop("closed by FlightGear")
                continue
            buf += data
            *lines, buf = buf.split(b"\n")
            for ln in lines:
                m = _REPLY.search(ln.decode("utf-8", "replace").replace("\r", ""))
                if m:
                    self._values[m.group(1)] = m.group(2)

    def _poll_loop(self) -> None:
        fast = [d["path"] for d in self.p["telemetry"].values() if d.get("fast")]
        slow = [d["path"] for d in self.p["telemetry"].values() if not d.get("fast")]
        n = 0
        while not self._stop.wait(0.1):
            if not (self.connected and self.enabled):
                continue
            for p in fast:
                self._send(f"get {p}")
            if n % 10 == 0:
                for p in slow:
                    self._send(f"get {p}")
            n += 1
