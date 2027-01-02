# Changelog

All notable changes to AstroPlay. Format: [Keep a Changelog](https://keepachangelog.com), versions: [SemVer](https://semver.org).

## [1.1.0]
### Added
- **FlightGear** tab on the phone: dual-axis joystick, throttle + rudder, live HUD (IAS / HDG / ALT / VS), G-force meter with MAX/MIN, mini artificial horizon, warnings, and four pages (FLIGHT / SYSTEMS / AP & NAV / TOOLS).
- FlightGear bridge + card in the PC app (HTTP/Telnet status, launch options with copy, aircraft type).
- Tilt mode (phone as a yoke), left-handed layout, Pause diagnostics with Telnet fallback.
- PC app: light/dark theme, device rename, rumble test, coloured ping, larger live controller preview, firewall help, update check.
- Release workflow: one-click Release with download buttons, stable file names, SHA-256 sums.
### Changed
- Android UI: one-line bottom navigation, unified type scale, Western digits, new Layouts screen, slimmer sliders and switches.
### Fixed
- CI: gradlew permission, vgamepad installer hang, PyInstaller flags.

## [1.0.0]
- First release: Wi-Fi (UDP) and USB (adb) links, QR pairing, Xbox 360 emulation (ViGEmBus), Game controller / Racing 1 / Racing 2 layouts, custom layout editor, tilt steering, haptics.
