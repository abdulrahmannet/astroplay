"""Local-only HTTP server for the UI (127.0.0.1) + JSON API.

Security: bound to loopback, every API call needs the per-run secret in `X-AstroPlay`
(custom header => browsers can't send it cross-site without a CORS preflight, which we never grant),
and the Host header must be 127.0.0.1/localhost (blocks DNS-rebinding).
"""
from __future__ import annotations

import json
import mimetypes
import os
import subprocess
import urllib.request
import secrets
import socket
import sys
import threading
import time
from collections import deque
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

from . import VERSION, config, driver, usb, wintitle
from .net import GamepadServer
from .netinfo import lan_ips, pairing_uri, qr_path
from .pad import check_driver

BASE = Path(getattr(sys, "_MEIPASS", Path(__file__).resolve().parent.parent))
WEB = BASE / "astroplay" / "web"
mimetypes.add_type("font/woff2", ".woff2")
mimetypes.add_type("text/javascript", ".js")


class Core:
    """Everything the UI talks to."""

    def __init__(self, cfg: dict, server: GamepadServer, mock: bool, exe_cmd: str, fg=None):
        self.cfg, self.server, self.mock, self.exe_cmd, self.fg = cfg, server, mock, exe_cmd, fg
        self.secret = secrets.token_urlsafe(16)
        self.log = deque(maxlen=80)
        self.driver_ok, self.driver_msg = check_driver(mock)
        self.usb_state = {"adb": False, "devices": [], "unauthorized": 0, "reversed": False}
        self.task = {"adb_install": "", "driver_install": ""}
        self.last_poll = time.monotonic()
        self.quit_event = threading.Event()
        self._stop_usb = threading.Event()
        self.fg_http_ok: bool | None = None
        self.server.aliases = cfg.setdefault("aliases", {})
        if self.fg and self.fg.preset not in self.fg.p["presets"]:
            self.fg.preset = cfg["fg_preset"] = next(iter(self.fg.p["presets"]))
        threading.Thread(target=self._usb_loop, daemon=True, name="usb").start()
        threading.Thread(target=self._fg_probe, daemon=True, name="fgprobe").start()

    def event(self, kind: str, payload) -> None:
        if kind == "log":
            self.log.appendleft(f"{time.strftime('%H:%M:%S')}  {payload}")

    def add_log(self, msg: str) -> None:
        self.event("log", msg)

    def _usb_loop(self) -> None:
        while not self._stop_usb.wait(3):
            try:
                st = usb.status(self.cfg["ws_port"])
                if self.cfg.get("usb_auto") and st["devices"] and not st["reversed"]:
                    ok, _ = usb.setup_reverse(self.cfg["ws_port"])
                    if ok:
                        st["reversed"] = True
                        self.add_log("USB tunnel enabled automatically")
                self.usb_state = st
            except Exception:  # noqa: BLE001
                pass

    def _fg_probe(self) -> None:
        """is FlightGear's web server (--httpd) answering on this PC?"""
        while not self._stop_usb.wait(3):
            try:
                urllib.request.urlopen(f"http://127.0.0.1:{self.cfg.get('fg_http_port', 8080)}/json/sim/aircraft", timeout=0.8).read(1)
                self.fg_http_ok = True
            except Exception:  # noqa: BLE001
                self.fg_http_ok = False

    def fg_state(self) -> dict | None:
        if not self.fg:
            return None
        st = self.fg.status()
        http, tel = self.cfg.get("fg_http_port", 8080), self.cfg.get("fg_port", 5401)
        st.update(http_port=http, telnet_port=tel, http_ok=self.fg_http_ok, telnet_ok=bool(st["connected"]),
                  args=f"--httpd={http} --telnet={tel}",
                  fw_cmd=f'netsh advfirewall firewall add rule name="FlightGear web" dir=in action=allow protocol=TCP localport={http} profile=private',
                  presets={k: {"name": v["name"], "desc_en": v.get("desc_en", ""), "desc_ar": v.get("desc_ar", "")} for k, v in self.fg.p["presets"].items()})
        return st

    def current_ip(self, ips: list[dict]) -> str:
        want = self.cfg.get("ip")
        return want if any(i["ip"] == want for i in ips) else ips[0]["ip"]

    def state(self) -> dict:
        self.last_poll = time.monotonic()
        ips = lan_ips()
        ip = self.current_ip(ips)
        uri = pairing_uri(ip, self.cfg["ws_port"], self.cfg["udp_port"], self.cfg["token"])
        return {"version": VERSION, "ips": ips, "ip": ip, "ws_port": self.cfg["ws_port"],
                "udp_port": self.cfg["udp_port"], "uri": uri, "qr": qr_path(uri),
                "clients": self.server.snapshot(),
                "driver": {"ok": self.driver_ok, "msg": self.driver_msg},
                "usb": self.usb_state, "task": self.task, "log": list(self.log),
                "fg": self.fg_state(),
                "firewall_cmd": f'netsh advfirewall firewall add rule name="AstroPlay" dir=in action=allow protocol=TCP localport={self.cfg["ws_port"]} profile=private && netsh advfirewall firewall add rule name="AstroPlay UDP" dir=in action=allow protocol=UDP localport={self.cfg["udp_port"]} profile=private',
                "settings": {"theme": self.cfg["theme"], "lang": self.cfg["lang"],
                             "usb_auto": self.cfg.get("usb_auto", True),
                             "autostart": config.autostart_enabled()}}

    # ---- actions
    def act(self, name: str, body: dict) -> dict:
        c = self.cfg
        if name == "select_ip":
            c["ip"] = str(body.get("ip", ""))
            config.save(c)
        elif name == "regen":
            c["token"] = secrets.token_hex(8)
            self.server.token = c["token"]
            config.save(c)
            self.add_log("New pairing code generated")
        elif name == "kick":
            self.server.kick(int(body.get("id", 0)))
        elif name == "settings":
            for k in ("theme", "lang"):
                if body.get(k) in (("light", "dark", "system") if k == "theme" else ("ar", "en")):
                    c[k] = body[k]
            if "theme" in body:
                wintitle.apply(c["theme"], wait=2.0)
            if "usb_auto" in body:
                c["usb_auto"] = bool(body["usb_auto"])
            if "autostart" in body:
                config.set_autostart(bool(body["autostart"]), self.exe_cmd + " --background")
            config.save(c)
        elif name == "usb_setup":
            ok, msg = usb.setup_reverse(c["ws_port"])
            self.add_log("USB tunnel " + ("enabled" if ok else f"failed: {msg}"))
            self.usb_state = usb.status(c["ws_port"])
            return {"ok": ok, "msg": msg}
        elif name == "install_adb":
            if not self.task["adb_install"]:
                def run():
                    self.task["adb_install"] = "running"
                    ok, msg = usb.install_adb()
                    self.task["adb_install"] = "" if ok else f"error: {msg}"
                    self.add_log("adb installed" if ok else f"adb install failed: {msg}")
                threading.Thread(target=run, daemon=True).start()
        elif name == "install_driver":
            ok, msg = driver.download_and_run()
            self.task["driver_install"] = "started" if ok else f"error: {msg}"
            self.add_log(f"Driver installer: {msg}")
        elif name == "recheck_driver":
            self.driver_ok, self.driver_msg = check_driver(self.mock)
            if self.driver_ok:
                self.task["driver_install"] = ""
        elif name == "fg_setup" and self.fg:
            if body.get("preset") in self.fg.p["presets"]:
                self.fg.preset = c["fg_preset"] = body["preset"]
            if "enabled" in body:
                self.fg.enabled = c["fg_enabled"] = bool(body["enabled"])
            for key, cfgkey in (("http_port", "fg_http_port"), ("telnet_port", "fg_port")):
                try:
                    v = int(body.get(key, 0))
                except (TypeError, ValueError):
                    v = 0
                if 1 <= v <= 65535:
                    c[cfgkey] = v
                    if cfgkey == "fg_port":
                        self.fg.set_port(v)
            config.save(c)
        elif name == "rename":
            self.server.rename(int(body.get("id", 0)), str(body.get("name", "")))
            config.save(c)
        elif name == "rumble_test":
            self.server.rumble_test(int(body.get("id", 0)))
        elif name == "usb_check":
            self.usb_state = usb.status(c["ws_port"])
            return {"ok": True, **self.usb_state}
        elif name == "firewall_open":
            if os.name == "nt":
                try:
                    subprocess.Popen(["control", "firewall.cpl"])
                    return {"ok": True}
                except OSError as e:
                    return {"ok": False, "msg": str(e)}
            return {"ok": False, "msg": "Windows only"}
        elif name == "update_check":
            return self._update_check()
        elif name == "quit":
            self.quit_event.set()
        return {"ok": True}

    def _update_check(self) -> dict:
        try:
            req = urllib.request.Request("https://api.github.com/repos/abdulrahmannet/astroplay/releases/latest", headers={"User-Agent": "AstroPlay"})
            with urllib.request.urlopen(req, timeout=8) as r:
                j = json.load(r)
            latest = str(j.get("tag_name", "")).lstrip("v")

            def key(v: str):
                return tuple(int(x) for x in v.split("-")[0].split(".") if x.isdigit())
            newer = bool(latest) and key(latest) > key(VERSION)
            return {"ok": True, "latest": latest, "newer": newer, "url": j.get("html_url", "")}
        except Exception as e:  # noqa: BLE001
            return {"ok": False, "msg": type(e).__name__}

    def close(self) -> None:
        self._stop_usb.set()


class Handler(BaseHTTPRequestHandler):
    core: Core
    port: int
    protocol_version = "HTTP/1.1"

    def log_message(self, *a):  # silence
        pass

    def _host_ok(self) -> bool:
        return self.headers.get("Host", "") in (f"127.0.0.1:{self.port}", f"localhost:{self.port}")

    def _send(self, code: int, body: bytes, ctype: str, extra: dict | None = None) -> None:
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        for k, v in (extra or {}).items():
            self.send_header(k, v)
        self.end_headers()
        self.wfile.write(body)

    def _json(self, obj, code=200) -> None:
        self._send(code, json.dumps(obj, ensure_ascii=False).encode(), "application/json; charset=utf-8")

    def do_GET(self):
        if not self._host_ok():
            return self._send(403, b"forbidden", "text/plain")
        u = urlparse(self.path)
        if u.path.startswith("/api/"):
            if self.headers.get("X-AstroPlay") != self.core.secret:
                return self._send(403, b"forbidden", "text/plain")
            if u.path == "/api/state":
                return self._json(self.core.state())
            return self._send(404, b"not found", "text/plain")
        if u.path in ("/", "/index.html"):
            if parse_qs(u.query).get("s", [""])[0] != self.core.secret:
                return self._send(403, b"open AstroPlay from the app", "text/plain")
            html = (WEB / "index.html").read_text("utf-8").replace("__SECRET__", self.core.secret)
            return self._send(200, html.encode(), "text/html; charset=utf-8")
        f = (WEB / u.path.lstrip("/")).resolve()
        if WEB.resolve() in f.parents and f.is_file():
            return self._send(200, f.read_bytes(), mimetypes.guess_type(f.name)[0] or "application/octet-stream")
        self._send(404, b"not found", "text/plain")

    def do_POST(self):
        if not self._host_ok() or self.headers.get("X-AstroPlay") != self.core.secret:
            return self._send(403, b"forbidden", "text/plain")
        n = int(self.headers.get("Content-Length") or 0)
        try:
            body = json.loads(self.rfile.read(n) or b"{}") if n < 4096 else {}
        except ValueError:
            body = {}
        name = urlparse(self.path).path.removeprefix("/api/")
        self._json(self.core.act(name, body if isinstance(body, dict) else {}))


def start_ui_server(core: Core) -> tuple[ThreadingHTTPServer, int]:
    s = socket.socket()
    s.bind(("127.0.0.1", 0))
    port = s.getsockname()[1]
    s.close()
    Handler.core, Handler.port = core, port
    httpd = ThreadingHTTPServer(("127.0.0.1", port), Handler)
    httpd.daemon_threads = True
    threading.Thread(target=httpd.serve_forever, daemon=True, name="ui").start()
    return httpd, port
