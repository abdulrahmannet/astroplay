from __future__ import annotations

import json
import os
import secrets
from pathlib import Path

from .protocol import DEFAULT_UDP_PORT, DEFAULT_WS_PORT

APPDATA = Path(os.environ.get("APPDATA", Path.home())) / "AstroPlay"
CFG_FILE = APPDATA / "config.json"
RUN_FILE = APPDATA / "run.json"

DEFAULTS = {"token": "", "ws_port": DEFAULT_WS_PORT, "udp_port": DEFAULT_UDP_PORT,
            "theme": "light", "lang": "ar", "ip": "", "usb_auto": True,
            "fg_enabled": True, "fg_port": 5401, "fg_http_port": 8080, "fg_preset": "ga", "aliases": {}}


def load() -> dict:
    cfg = dict(DEFAULTS)
    try:
        cfg.update(json.loads(CFG_FILE.read_text("utf-8")))
    except (OSError, ValueError):
        pass
    if not cfg["token"]:
        cfg["token"] = secrets.token_hex(8)
    save(cfg)
    return cfg


def save(cfg: dict) -> None:
    try:
        APPDATA.mkdir(parents=True, exist_ok=True)
        CFG_FILE.write_text(json.dumps(cfg, ensure_ascii=False), "utf-8")
    except OSError:
        pass


# ---- start with Windows (HKCU Run key; no admin needed)
_RUN_KEY = r"Software\Microsoft\Windows\CurrentVersion\Run"


def autostart_enabled() -> bool:
    try:
        import winreg
        with winreg.OpenKey(winreg.HKEY_CURRENT_USER, _RUN_KEY) as k:
            winreg.QueryValueEx(k, "AstroPlay")
            return True
    except Exception:  # noqa: BLE001
        return False


def set_autostart(on: bool, exe_cmd: str) -> bool:
    try:
        import winreg
        with winreg.OpenKey(winreg.HKEY_CURRENT_USER, _RUN_KEY, 0, winreg.KEY_SET_VALUE) as k:
            if on:
                winreg.SetValueEx(k, "AstroPlay", 0, winreg.REG_SZ, exe_cmd)
            else:
                try:
                    winreg.DeleteValue(k, "AstroPlay")
                except FileNotFoundError:
                    pass
        return True
    except Exception:  # noqa: BLE001
        return False
