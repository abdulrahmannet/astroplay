"""Colours the Windows title bar of the AstroPlay window to match the app theme (Windows 10 dark flag, Windows 11 full colours)."""
from __future__ import annotations

import os
import threading
import time

_THEMES = {"light": ("#F6F1E9", "#2D221B", 0), "dark": ("#20212B", "#F5EFE6", 1)}


def _bgr(hex_color: str) -> int:
    r, g, b = int(hex_color[1:3], 16), int(hex_color[3:5], 16), int(hex_color[5:7], 16)
    return r | (g << 8) | (b << 16)


def system_is_dark() -> bool:
    try:
        import winreg
        with winreg.OpenKey(winreg.HKEY_CURRENT_USER, r"Software\Microsoft\Windows\CurrentVersion\Themes\Personalize") as k:
            return winreg.QueryValueEx(k, "AppsUseLightTheme")[0] == 0
    except Exception:  # noqa: BLE001
        return False


def apply(theme: str, title: str = "AstroPlay", wait: float = 12.0) -> None:
    """Non-blocking. Safe to call repeatedly (e.g. when the user switches theme)."""
    if os.name != "nt":
        return

    def run() -> None:
        import ctypes
        name = ("dark" if system_is_dark() else "light") if theme == "system" else (theme if theme in _THEMES else "light")
        bg, fg, dark = _THEMES[name]
        hwnd, end = 0, time.time() + wait
        while time.time() < end:
            hwnd = ctypes.windll.user32.FindWindowW(None, title)
            if hwnd:
                break
            time.sleep(0.3)
        if not hwnd:
            return
        dwm = ctypes.windll.dwmapi

        def put(attr: int, value: int) -> None:
            v = ctypes.c_int(value)
            dwm.DwmSetWindowAttribute(hwnd, attr, ctypes.byref(v), 4)

        put(20, dark)              # DWMWA_USE_IMMERSIVE_DARK_MODE (Windows 10 1903+)
        put(35, _bgr(bg))          # DWMWA_CAPTION_COLOR           (Windows 11)
        put(36, _bgr(fg))          # DWMWA_TEXT_COLOR              (Windows 11)
        put(34, _bgr(bg))          # DWMWA_BORDER_COLOR            (Windows 11)

    threading.Thread(target=run, daemon=True, name="titlebar").start()
