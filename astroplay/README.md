[🇪🇬 النسخة العربية](./README.ar.md)

# AstroPlay

Turn an Android phone into a Windows Xbox 360 controller — over **Wi-Fi (UDP)** or **USB (adb reverse)**.
Small, ad-free, no account, no analytics. An [Abdulrahman Studio](https://github.com/abdulrahmannet) app.

| | |
|---|---|
| **Android** (`AstroPlay-android-x.y.z.apk`) | Kotlin + Jetpack Compose, min Android 8.0. Multi-touch pads, tilt steering, haptics + game rumble, QR pairing, layout editor. |
| **Windows** (`AstroPlay-windows-x.y.z.exe`) | One portable file. Emulates an Xbox 360 pad through the ViGEmBus driver. UI opens in a chrome-less Edge/Chrome window (already on your PC) so the exe stays small. |

Download both from the [latest release](../../releases/latest).

## Quick start
1. **PC:** run `AstroPlay.exe`. If it says the ViGEmBus driver is missing press *Install driver* (UAC prompt, one time).
2. **Wi-Fi:** phone + PC on the same network → in the app tap *Connect* → *Scan code*.
   Windows Firewall prompt → allow on **Private** networks.
3. **USB:** enable *USB debugging* on the phone, plug the cable. In the PC app open the **USB** tab → *Download ADB* (only if you don't have it). The tunnel is enabled automatically. In the app choose USB and scan the code once.
   *(No developer options? Turn on USB tethering instead and use the Wi-Fi flow.)*
4. Pick a layout (Game controller / Racing 1 / Racing 2 / your own) and play. Racing layouts steer by tilting the phone like a wheel.

## Features
- Layouts: Game controller, Racing 1, Racing 2 + custom layouts (drag, resize, add, remove, rename, duplicate, delete)
- Full multi-touch (gas + steering + nitro at once), D-pad with diagonals, 2 sticks, triggers, bumpers, L3/R3, Start/Back/Guide
- Tilt steering: sensitivity 15–90° (default 60°), deadzone 0–50 % (default 10 %), invert, recenter button
- Haptics: button ticks + real XInput rumble from the game
- Up to 4 phones = 4 controllers; live input viewer and latency per device on the PC
- Brand identity: Warm Sandstone (light, default) / Desert Dusk (dark), Arabic (default, RTL) + English

## FlightGear (preview)
Start FlightGear with `--httpd=8080`, open the **FlightGear** tab in the app, enter the PC IP and tap *Start flying*: joystick, throttle, rudder, trim/flaps/gear/brakes and live IAS/ALT/HDG/VS in a landscape HUD cockpit. See [docs/UPDATES.md](docs/UPDATES.md).

## How it stays fast
Input is a fixed **20-byte binary packet** sent on every change and at ≥30 Hz as a heartbeat (up to ~120 Hz while touching). Wi-Fi uses UDP after a PONG proves it works, otherwise it falls back to the WebSocket automatically. The PC releases all buttons after 500 ms of silence, so a lost packet can never leave a button stuck. See [docs/PROTOCOL.md](docs/PROTOCOL.md).

## Build from source
```bash
# PC (Windows, Python 3.10+)
pip install -r server/requirements.txt
cd server && python -m astroplay            # add --mock to run without the driver
python -m unittest discover -s tests

# Android (JDK 17)
cd android && ./gradlew :app:testDebugUnitTest :app:assembleRelease
```
No phone? `python server/sim_phone.py "<pairing link>" --udp` pretends to be one.

## Releasing from GitHub
1. Push the repo; **Actions** builds both apps on every push (artifacts are attached to the run).
2. `git tag v1.0.0 && git push origin v1.0.0` → the workflow builds, tests and publishes a **Release** with the APK, the exe and `SHA256SUMS.txt`.
3. *(Recommended)* sign the APK with your own key so updates install over older versions:
   ```bash
   keytool -genkeypair -v -keystore astroplay.jks -alias astroplay -keyalg RSA -keysize 4096 -validity 10000
   base64 -w0 astroplay.jks     # paste into the secret ANDROID_KEYSTORE_B64
   ```
   Repository secrets: `ANDROID_KEYSTORE_B64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Without them the APK is signed with the debug key (still installable).
4. The Windows exe is **not code-signed**: SmartScreen / some antivirus may warn about unsigned PyInstaller builds. Publish the SHA-256 (done automatically) or sign with your own certificate.

## Notes
- Targets Android 15 (API 35). Targeting API 37 later requires the `ACCESS_LOCAL_NETWORK` runtime permission.
- ViGEmBus is retired upstream (last release 1.22.0) but still works on Windows 10/11; [VIIPER](https://github.com/Alia5/VIIPER) is the successor to evaluate.
- Local traffic is not encrypted — use trusted networks. A 16-hex pairing code is required to connect.

## Licences
MIT. Icons: Lucide (ISC). Fonts: Exo 2, Scheherazade New, JetBrains Mono (SIL OFL). Libraries: OkHttp, ZXing (Apache-2.0), websockets (BSD), vgamepad (MIT), segno (BSD), psutil (BSD). ViGEmBus (BSD-3) is downloaded from its official release.
AstroPlay is an independent project, not affiliated with other "remote gamepad" apps.
