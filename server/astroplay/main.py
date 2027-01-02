"""AstroPlay PC companion entry point."""
from __future__ import annotations

import argparse
import json
import os
import shutil
import sys
import time
import urllib.request

from . import VERSION, config, launcher, wintitle
from .flightgear import FGBridge
from .net import GamepadServer
from .pad import make_pad_factory
from .ui_server import Core, start_ui_server


def _exe_cmd() -> str:
    return f'"{sys.executable}"' if getattr(sys, "frozen", False) else f'"{sys.executable}" -m astroplay'


def _existing_instance() -> tuple[int, str] | None:
    try:
        run = json.loads(config.RUN_FILE.read_text("utf-8"))
        req = urllib.request.Request(f"http://127.0.0.1:{run['port']}/api/state", headers={"X-AstroPlay": run["secret"]})
        urllib.request.urlopen(req, timeout=1.5).read()
        return run["port"], run["secret"]
    except Exception:  # noqa: BLE001
        return None


def main(argv=None) -> int:
    if sys.stdout is None or sys.stderr is None:          # windowed exe has no console
        sys.stdout = sys.stderr = open(os.devnull, "w")
    ap = argparse.ArgumentParser(prog="astroplay", description="AstroPlay PC companion")
    ap.add_argument("--background", action="store_true", help="no window (used by 'start with Windows')")
    ap.add_argument("--mock", action="store_true", help="fake pad, no ViGEmBus needed (development)")
    ap.add_argument("--no-window", action="store_true", help="print the UI link instead of opening a window")
    ap.add_argument("--ws-port", type=int)
    ap.add_argument("--udp-port", type=int)
    ap.add_argument("--token")
    ap.add_argument("--version", action="store_true")
    a = ap.parse_args(argv)
    if a.version:
        print(VERSION)
        return 0

    cfg = config.load()
    for k, v in (("ws_port", a.ws_port), ("udp_port", a.udp_port), ("token", a.token)):
        if v:
            cfg[k] = v

    inst = _existing_instance()
    if inst:                                               # already running -> just show its window
        if not a.background:
            launcher.open_window(f"http://127.0.0.1:{inst[0]}/?s={inst[1]}", launcher.new_profile_dir())
        return 0

    holder: dict = {}
    fg = FGBridge(port=cfg.get("fg_port", 5401), preset=cfg.get("fg_preset", "ga"), enabled=cfg.get("fg_enabled", True),
                  log=lambda m: holder["core"].add_log(m))
    server = GamepadServer(cfg["ws_port"], cfg["udp_port"], cfg["token"], make_pad_factory(a.mock),
                           lambda k, p: holder["core"].event(k, p), fg=fg)
    core = Core(cfg, server, a.mock, _exe_cmd(), fg)
    holder["core"] = core
    try:
        server.start()
    except OSError as e:
        print(f"Cannot listen on ports {cfg['ws_port']}/{cfg['udp_port']}: {e}", file=sys.stderr)
        return 2
    fg.start()
    core.add_log(f"Listening  ws:{cfg['ws_port']}/tcp  udp:{cfg['udp_port']}/udp")
    if not core.driver_ok:
        core.add_log(f"ViGEmBus driver not available: {core.driver_msg}")

    httpd, port = start_ui_server(core)
    url = f"http://127.0.0.1:{port}/?s={core.secret}"
    config.APPDATA.mkdir(parents=True, exist_ok=True)
    config.RUN_FILE.write_text(json.dumps({"port": port, "secret": core.secret, "pid": os.getpid()}), "utf-8")

    proc, profile = None, None
    try:
        if a.no_window:
            print(url, flush=True)
        elif not a.background:
            profile = launcher.new_profile_dir()
            proc = launcher.open_window(url, profile)
            wintitle.apply(cfg.get("theme", "light"))
        while not core.quit_event.is_set():
            if proc is not None and proc.poll() is not None:   # window closed -> quit
                break
            if proc is None and not a.background and not a.no_window and time.monotonic() - core.last_poll > 180:
                break                                          # plain-tab fallback: tab gone for 3 min
            time.sleep(0.4)
    except KeyboardInterrupt:
        pass
    finally:
        core.close()
        fg.stop()
        server.stop()
        httpd.shutdown()
        try:
            config.RUN_FILE.unlink()
        except OSError:
            pass
        if proc is not None and proc.poll() is None:
            proc.terminate()
        if profile:
            shutil.rmtree(profile, ignore_errors=True)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
