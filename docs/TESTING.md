# First real-device test checklist

Nothing below has been verified on real hardware yet. Tick each item and open an issue for anything that fails.

## Pairing and input
- [ ] PC app opens; QR visible; Windows Firewall prompt allowed (private network)
- [ ] Phone scans the QR and shows "Connected" with a ping under 25 ms
- [ ] `joy.cpl` shows an Xbox 360 controller and every button / stick / trigger moves
- [ ] Two fingers at once (gas + steering + button) do not drop inputs
- [ ] USB: unplug Wi-Fi, plug the cable, tunnel becomes active, phone connects to 127.0.0.1
- [ ] Rumble test button vibrates the phone; a game's rumble does too

## Racing layouts
- [ ] Tilt steering direction is correct (use Invert in Settings if not); Recenter works
- [ ] Sensitivity and deadzone sliders change the feel immediately

## FlightGear (start with `--httpd=8080 --telnet=5401`)
- [ ] Phone connects; IAS / ALT / HDG / VS update live
- [ ] Joystick pitch direction is right (Invert Pitch if not); rudder re-centres
- [ ] Pause freezes the sim (check Settings → Diagnostics if it does not)
- [ ] Gear, brakes, flaps, trim, lights respond; SYSTEMS / AP & NAV values are not all "--"
- [ ] G-meter reads about +1.0G in level flight
