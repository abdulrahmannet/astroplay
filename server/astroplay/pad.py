"""Virtual Xbox 360 controller (ViGEmBus via vgamepad) + a mock for tests."""
from __future__ import annotations

from typing import Callable

from .protocol import PadState

RumbleCb = Callable[[int, int], None]


class VirtualPad:
    def __init__(self, on_rumble: RumbleCb):
        import vgamepad as vg  # lazy: only works on Windows with ViGEmBus installed
        self._pad = vg.VX360Gamepad()
        self._on_rumble = on_rumble
        self._pad.register_notification(callback_function=self._notify)
        self._pad.reset()
        self._pad.update()

    def _notify(self, client, target, large_motor, small_motor, led_number, user_data):
        try:
            self._on_rumble(int(large_motor), int(small_motor))
        except Exception:
            pass

    def apply(self, s: PadState) -> None:
        r = self._pad.report
        r.wButtons = s.buttons
        r.bLeftTrigger, r.bRightTrigger = s.lt, s.rt
        r.sThumbLX, r.sThumbLY, r.sThumbRX, r.sThumbRY = s.lx, s.ly, s.rx, s.ry
        self._pad.update()

    def neutral(self) -> None:
        self._pad.reset()
        self._pad.update()

    def close(self) -> None:
        pad, self._pad = self._pad, None
        if pad is None:
            return
        for fn in (pad.unregister_notification, pad.reset, pad.update):
            try:
                fn()
            except Exception:
                pass
        del pad  # destructor unplugs the virtual device


class MockPad:
    def __init__(self, on_rumble: RumbleCb):
        self.last = None

    def apply(self, s: PadState) -> None:
        self.last = s

    def neutral(self) -> None:
        self.last = None

    def close(self) -> None:
        pass


def make_pad_factory(mock: bool):
    return MockPad if mock else VirtualPad


def check_driver(mock: bool) -> tuple[bool, str]:
    """Can we create a virtual pad right now? (False => ViGEmBus missing / not Windows)"""
    if mock:
        return True, "mock"
    try:
        p = VirtualPad(lambda a, b: None)
        p.close()
        return True, "ok"
    except Exception as e:  # noqa: BLE001
        return False, f"{type(e).__name__}: {e}"
