<div align="center">

<img src="brand/logo/astroplay-icon-256.png" width="112" alt="AstroPlay">

# AstroPlay

**Turn your Android phone into a Windows game controller — and a FlightGear cockpit.**
Wi-Fi or USB · QR pairing · free, no ads, no account

<a href="../../releases/latest/download/AstroPlay-android.apk"><img alt="Download for Android (APK)" src="https://img.shields.io/badge/%F0%9F%93%B1%20Download-Android%20APK-3DDC84?style=for-the-badge&logo=android&logoColor=white" height="54"></a>
&nbsp;
<a href="../../releases/latest/download/AstroPlay-windows.exe"><img alt="Download for Windows (EXE)" src="https://img.shields.io/badge/%F0%9F%92%BB%20Download-Windows%20EXE-0078D4?style=for-the-badge&logo=windows&logoColor=white" height="54"></a>

<sub>Windows 10 / 11 · Android 8.0+ · [All releases](../../releases) · [Arabic / العربية](./README.ar.md)</sub>

</div>

---

## Get started in 3 steps
1. **PC:** download and run `AstroPlay-windows.exe`. If it asks for the *ViGEmBus* driver, press **Install driver** (one-time admin prompt).
2. **Phone:** install `AstroPlay-android.apk` (allow installs from this source).
3. **Pair:** put the phone and PC on the same Wi-Fi, open AstroPlay on the phone → **Connect → Scan code** and scan the QR shown on the PC. Pick a layout and play.

> **Prefer a cable?** Enable *USB debugging* on the phone, plug it in, open the **USB** tab in the PC app and scan the code once. The tunnel is enabled automatically.

## What you get
| | |
|---|---|
| 🎮 **Gamepad** | Xbox 360 controller on Windows: two sticks, D-pad, triggers, bumpers, L3/R3, Start/Back/Guide, full multi-touch |
| 🏎️ **Racing** | Tilt the phone like a wheel. Adjustable sensitivity (15–90°), deadzone, invert and a Recenter button |
| ✏️ **Your own layouts** | Drag, resize, add and remove controls; rename, duplicate, delete |
| ✈️ **FlightGear** | Joystick + throttle + rudder, live HUD, G-force meter, four panels (Flight, Systems, AP & Nav, Tools) — see below |
| 📳 **Haptics** | Button ticks and the game's real rumble on your phone |
| 👥 **Up to 4 phones** | Four controllers at once, with live input view and latency per device |
| 🎨 **Made to be small** | Light/dark themes, Arabic (RTL) and English, no ads, no tracking |

## FlightGear
1. Start FlightGear with `--httpd=8080` (launcher → *Settings → Additional Settings*).
2. Allow FlightGear in Windows Firewall (private network).
3. In the app open the **FlightGear** tab, enter your PC's IP, tap **Connect**, then **Start flying**.

Need Pause to work over Telnet as well? Add `--telnet=5500` and enable it in the FlightGear settings dialog.

## Troubleshooting
| Problem | Try this |
|---|---|
| Phone can't connect | Same Wi-Fi? Allow AstroPlay in Windows Firewall (PC app → *Firewall help*). Some routers isolate devices ("AP isolation") — use USB instead. |
| Windows warns about the EXE | The file is not code-signed yet. Compare its SHA-256 with `SHA256SUMS.txt` on the release page, then *More info → Run anyway*. |
| No controller appears in games | Install the ViGEmBus driver from the PC app, then reboot if Windows asks. |
| Steering is reversed | Settings → *Invert steering*. |
| FlightGear controls do nothing | Check that FlightGear was started with `--httpd=8080` and read *Settings → Diagnostics* on the phone. Property names differ between aircraft. |

## Status
AstroPlay is young. The protocol, the PC server and the layout logic are covered by automated tests; the first real-device checklist is in [docs/TESTING.md](docs/TESTING.md). Please [open an issue](../../issues/new/choose) for anything that misbehaves.

## Build from source
```bash
# PC (Windows, Python 3.10+)
pip install -r server/requirements.txt
cd server && python -m astroplay           # add --mock to run without the driver
python -m unittest discover -s tests

# Android (JDK 17)
cd android && ./gradlew :app:testDebugUnitTest :app:assembleRelease
```
No phone at hand? `python server/sim_phone.py "<pairing link>" --udp` pretends to be one.

## Releasing
Actions → **Build & Release** → *Run workflow* → enter a version (for example `1.2.0`). The workflow builds both apps, runs the tests, and publishes a Release with download buttons, stable file names and SHA-256 sums.
Run **Create Android signing key** once (while the repo is private) and store the four secrets it prints, so every APK is signed with the same key and can update the previous one.

## Privacy & security
No accounts, ads or analytics. Traffic stays on your local network (or the USB cable) and is **not encrypted**, so use networks you trust. A 16-character pairing code is required to connect; create a new one any time from the PC app.

## Credits & licences
MIT licence. Icons: [Lucide](https://lucide.dev) (ISC). Fonts: Exo 2, Scheherazade New, JetBrains Mono (SIL OFL). Libraries: OkHttp and ZXing (Apache-2.0), websockets, segno, psutil (BSD), vgamepad (MIT). The ViGEmBus driver is downloaded from its official release.
FlightGear is an independent open-source project; its logo belongs to its authors. AstroPlay has no affiliation with or endorsement from FlightGear or any other "remote gamepad" app.
