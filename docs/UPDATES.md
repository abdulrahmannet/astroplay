# AstroPlay — ملف التحديثات والخطة (الإصدار 1.1)

> الغرض من الملف: مقارنة اللي اتبنى فعلاً بالمواصفات الكاملة اللي كتبتها، وتحديد المتبقي، وإضافة **خانة الألعاب** مع أول لعبة: **FlightGear**.
> رموز الحالة: ✅ تم ومُختبر · 🟡 تم جزئياً أو بشكل مختلف · ❌ لم يُنفَّذ · 🆕 اتضاف في هذا التحديث.
> أمانة: كل اللي هنا اتختبر بالمحاكاة (سيرفر وهمي/هاتف وهمي). **لم يُجرَّب** على ويندوز حقيقي مع FlightGear حقيقي ولا على هاتف حقيقي، فحط ده في الحسبان عند التجربة الأولى.

---

## 0) 🆕 شاشة FlightGear على الهاتف (حسب مواصفات «FlightGear Joystick & Cockpit Tab»)

تبويب رابع في الشريط السفلي باسم **FlightGear** (بشعاره)، ومنه زر «ابدأ الطيران» يفتح قمرة قيادة أفقية. **الهاتف يتصل مباشرة بسيرفر FlightGear** (`--httpd=8080`) بدون المرور على برنامج الكمبيوتر.

**طريقة الاتصال (متحقَّق منها من سورس FlightGear نفسه `src/Network/http`):**
- القراءة: `GET http://IP:8080/json/<property>` كل 200ms ← حقل `value`.
- الكتابة: WebSocket `ws://IP:8080/PropertyListener` برسالة `{"command":"set","nodes":[...],"values":[...]}` (تُجمَّع كل 25ms = 40Hz، وتُرسل القيم المتغيرة فقط).
- بديل تلقائي لو الـ WebSocket غير متاح: `GET /props/<property>/?value=..&submit=update`. (علامة `/` قبل `?` ضرورية: معالج FlightGear يحذف حرفاً قبل علامة الاستفهام.)

| مواصفة الملف | الحالة | أين |
|---|---|---|
| حقل IP + Port (8080) + مؤشر Connected/Disconnected + Auto-reconnect | ✅ | `FlightGearTab.kt` + `FlightGearService.kt` |
| قراءة كل 200ms: IAS · ALT · HDG · VS · الوقود · العجلات · الفلابس (بنفس المسارات) | ✅ | `FlightGearService.pollLoop` |
| إرسال 30–50Hz: Aileron · Elevator · Rudder · Throttle | ✅ | تجميع كل 25ms (40Hz) |
| Gear (true/false) · Parking (0/1) · Brakes L/R (0/1) · Speedbrake · Flaps · Pitch Trim · Pause | ✅ | أزرار القمرة |
| الثيم: Landscape إجباري، ألوان HUD (`#12161A` `#1E252B` `#323C46` `#00FF66` `#F5B041` `#E74C3C`)، خط JetBrains Mono | ✅ | `Hud` في `FlightGearTab.kt` |
| يسار: Throttle عمودي كبير + IDLE / MIL 80% / MAX 100% (أحمر) + Rudder أفقي يرجع للمنتصف | ✅ | `ThrottleSlider.kt` (`CenteringSlider`) |
| وسط: شريط HUD (IAS/ALT/HDG/VS + وقود/عجلات/فلابس) + شبكة أزرار: GEAR · PARKING BRAKE · BRAKE (Hold) · SPEEDBRAKE · FLAPS −/+ · TRIM −/0/+ · LIGHTS · VIEW · PAUSE مع اهتزاز | ✅ | |
| يمين: جويستيك ثنائي المحور بـ Spring-back ناعم | ✅ | `JoystickWidget.kt` |
| نافذة الإعدادات: IP/Port · Invert Pitch (Y) · Sensitivity · Deadzone · Haptic | ✅ | `FgSettingsDialog` |
| Multi-touch كامل (جويستيك + Throttle + أزرار معاً) | ✅ | كل عنصر يلتقط إصبعه المستقل |
| Keep Screen On | ✅ | `GameWindow(keepOn = true)` |
| انقطاع الاتصال بدون Crash/تجميد | ✅ | كل استدعاء شبكة داخل try/catch، والواجهة تقرأ حالة فقط |
| فصل الكود: `FlightGearService` · `JoystickWidget` · `ThrottleSlider` · `FlightGearTab` | ✅ | |

**اتجاه الـ Pitch:** دفع العصا لأعلى الشاشة = عصا للأمام = أنف لأسفل = `elevator = +1` في FlightGear (مستنتج من كود طيار آلي حقيقي). لو إحساسك معكوس فعّل **Invert Pitch (Y)** من الإعدادات.

**لتجربتها:** شغّل FlightGear بـ `--httpd=8080`، اسمح له في جدار الحماية (شبكة خاصة)، وفي التطبيق اكتب عنوان الكمبيوتر ← Connect ← ابدأ الطيران. (بطاقة FlightGear في برنامج الكمبيوتر تعرض الأمر وتنسخه.)

> ⚠ الكود لم يُبنَ على Android SDK هنا؛ المنطق (الـ Deadzone/Sensitivity/الـ Elevator وتنسيق رسالة الـ WebSocket) اتختبر بـ Kotlin وتحقق Python من صحة الـ JSON. أول بناء في GitHub Actions هو الاختبار الحقيقي لواجهة Compose.

---

## 0.5) 🆕 الجولة الثانية: تحديثات FlightGear + تنظيف الواجهات (أندرويد وويندوز)

**أندرويد — شاشة FlightGear**
| البند | الحالة |
|---|---|
| زر **PAUSE**: يكتب `/sim/freeze/master` **و** `/sim/freeze/clock` ثم يقرأ القيمة للتأكد، ويسجل في «التشخيص» لو تجاهلها FlightGear، ويجرّب Telnet (`run pause`) على منفذ قابل للتعديل (5500) عند تفعيله. يتحول لـ `PAUSED` بلون كهرماني/أحمر | ✅ (السبب الجذري على لعبتك الحقيقية لم يُتحقق منه، التشخيص سيكشفه) |
| قراءة JSON بطلب واحد لكل مجموعة (`/json/<parent>?d=1`) مع رجوع تلقائي لقراءة كل خاصية، وعرض `--` للخصائص الناقصة | ✅ |
| WebSocket `addListener` لدفع القيم + Fallback تلقائي لـ HTTP (يبطّأ الـ Polling لـ 1Hz عندما تصل الدفعات) | ✅ (صيغة الرسائل من سورس FlightGear، غير مجرَّبة على نسخة حقيقية) |
| اتجاه `LTR` دائماً في القمرة + ترتيب العدادات IAS \| HDG \| ALT \| VS | ✅ |
| تنظيف الأزرار (`PARK BRK`، `BRAKES`+`HOLD`، `FLAPS -/+` بدون نسبة، LED لكل مفتاح)، زر `RETRY`، وعرض `IP:Port` | ✅ |
| تبديل اليد (HOTAS / أعسر) من الإعدادات واختصار علوي `STICK R/L` ومحفوظ | ✅ |
| عداد **G-Force** (قوس بألوان، MAX/MIN + RST، مصدر `z-accel × -0.03108095` ثم `nlf`، اهتزاز تحذيري عند >7G أو <-2G) | ✅ |
| 4 صفحات: **FLIGHT** (أفق صناعي مصغّر، G، Mach، AGL، AoA مع تحذير Stall، Sideslip + الأزرار) · **SYSTEMS** (N1/N2/وقود/دفع/حريق + محرك/كهرباء/APU/عجلات/إضاءة/جليد/أسطح + قسم عسكري بغطاء أمان وضغطة مطوّلة) · **AP & NAV** (أوضاع الطيار + أهداف HDG/ALT/AGL/VS/SPD/Mach + إحداثيات + Phi) · **TOOLS** (مؤقت، معدلات الدوران، تحذيرات، تبديل اليد، **Tilt Mode** + معايرة، سجل) | ✅ |
| شريط تحذيرات وامض: FIRE · LOW FUEL · HIGH G · GEAR UP · STALL/AoA | ✅ |
| معاينة بث الشاشة (MJPEG) وخريطة Phi **داخل** التطبيق | 🟡 تُفتح في المتصفح بدل WebView |

**أندرويد — الواجهة العامة**
شريط سفلي 4 تبويبات متساوية بسطر واحد (ارتفاع 70dp) · أيقونة الإعدادات استُبدلت بأيقونة «Tune» خطية لأن القديمة اختفت · أيقونة FlightGear صارت طائرة خطية أحادية اللون · سلم الخطوط: 22/17/14/13/11.5/10 · أرقام إنجليزية في كل مكان · عزل LTR للأرقام والـ IP · شاشة FlightGear بحقول LTR وأخطاء عربية مفهومة وأزرار `إعادة المحاولة`/`إلغاء` وصندوق أمر بزر `نسخ` · الرئيسية: نقطة خضراء + `P1 · Wi-Fi UDP` + شارة بنغ ملونة + بطاقة «تخطيط جديد» متقطعة · شبكة بمعاينة Racing 1 متوازنة · شاشة التخطيطات بتصميم جديد (اسم + ⋮ + شارة `جاهز` + أزرار 40dp) · الإعدادات: مفاتيح أصغر، منزلقات رفيعة، «الافتراضي: 60°» قابل للضغط للإرجاع.

**ويندوز**
شريط العنوان يتبع الثيم (`theme-color`، أفضل جهد في وضع تطبيق Edge) · تذييل مدمج (الإصدار، فحص التحديثات، الثيم فاتح/داكن/تلقائي، التشغيل مع ويندوز) · بطاقة الأجهزة بتخطيط جديد: اسم + شارات بنفس الارتفاع (أخضر للذراع، بنج ملوّن <25 أخضر ≤60 كهرماني >60 أحمر) + أزرار `اختبار الاهتزاز` و`إعادة تسمية` و`قطع الاتصال` + معاينة أكبر بأشرطة LT/RT وتسميات View/Home/Menu · العنوان `192.168.1.13:8765` معزول LTR مع نسخ · إرشادات جدار الحماية (أمر + فتح الإعدادات) · زر `تحقق من الكابل` · بطاقة FlightGear: مؤشرا `HTTP` و`Telnet`، صندوق أمر `--httpd=8080 --telnet=5401` بزر نسخ، منافذ قابلة للتعديل، نوع الطائرة الافتراضي «Fixed-wing» مع شرح، زر Phi، وفاصل قبل إخلاء المسؤولية · نافذة أكبر.

**ما لم يُنفَّذ (وسببه)**
- **تغيير رقم اللاعب P1/P2:** ويندوز نفسه يعيّن خانة XInput حسب ترتيب التوصيل، فلا يمكن فرضه من التطبيق.
- **التصغير بجانب الساعة (System Tray):** يحتاج مكتبة/كود أصلي إضافي؛ مؤجَّل.
- **شريط عنوان ويندوز الأسود الحقيقي (DWM):** نافذة Edge تتحكم فيه؛ استخدمنا `theme-color` فقط.

---

## 1) مصفوفة الحالة مقابل المواصفات

### الاتصال والاقتران
| البند | الحالة | ملاحظات |
|---|---|---|
| Wi-Fi بـ UDP (حزمة 20 بايت) + WebSocket للتحكم | ✅ | fallback تلقائي لـ WebSocket لو UDP متحجوب |
| USB عبر `adb reverse` + تنزيل ADB بضغطة + تفعيل تلقائي | ✅ | يحتاج «تصحيح USB» على الهاتف |
| QR على شاشة الكمبيوتر + ماسح QR في الهاتف | ✅ | ZXing (بدل ML Kit، لأن بعض الهواتف مثل Huawei بدون Google Play Services) |
| محتوى الـ QR = JSON موقّع (v, hostName, ips[], ports, sessionToken 256-bit, PIN 6 أرقام, expiresAt) | 🟡 | الحالي رابط `astroplay://ip:port?k=…` بكود 64-bit بدون انتهاء ولا PIN → **مرحلة 3** |
| تشفير الاتصال (Encryption) | ❌ | مرحلة 3 (Noise/TLS-PSK) |
| ping + زمن الاستجابة لكل جهاز | ✅ | |
| حالة البطارية للجهاز | ❌ | مرحلة 2 (حقل في رسالة stats) |
| حظر جهاز (Ban) | ❌ | الفصل (Disconnect) موجود ✅ |
| حتى 4 أجهزة | ✅ | |

### تطبيق الكمبيوتر
| البند | الحالة | ملاحظات |
|---|---|---|
| ملف `.exe` واحد محمول | ✅ (يُبنى بالـ CI) | لم يُجرَّب على ويندوز حقيقي بعد |
| مثبّت Setup (Inno Setup/WiX) + قواعد Firewall + تعريفات | ❌ | مرحلة 5 |
| ViGEmBus (Xbox 360) + كشف التعريف + تثبيت بنقرة | ✅ | 1.22.0 |
| DualShock 4 | ❌ | مرحلة 5 |
| vJoy (8 محاور/128 زر/4 POV) + تنبيه HVCI | ❌ | مرحلة 5 — مهم للطيران |
| SendInput (ماوس/كيبورد/ماكرو) | ❌ | مرحلة 5 |
| واجهة `IControllerBackend` | 🟡 | `VirtualPad`/`MockPad` بنفس الشكل، تُصاغ رسمياً مع vJoy |
| **FlightGear Bridge** (telnet props) | 🆕 ✅ | في الكمبيوتر: اتبنى واتختبر (انظر 3) |
| FlightGear عبر UDP generic / WebSocket PropertyListener | ❌ | تحسين مرحلة 4 (للتيليمتري الأسرع) |
| بطاقة Connect + بطاقة Connected devices + إصدار | ✅ | |
| شريط سفلي بحالة التعريفات (ViGEm/vJoy/FG) | 🟡 | ViGEm يظهر كتنبيه عند الغياب؛ بطاقة FlightGear 🆕 |
| التقنية: .NET 8 / Rust+Tauri / WinUI | 🟡 **انحراف مقصود** | Python + واجهة HTML في نافذة Edge/Chrome. السبب: حجم صغير + اختبارنا الكامل بدون ويندوز. الواجهة والبروتوكول منفصلان، فنقل الـ Backend لـ Rust/C# لاحقاً ممكن بدون لمس الهاتف |

### تطبيق الأندرويد
| البند | الحالة | ملاحظات |
|---|---|---|
| Kotlin + Compose، لمس متعدد، بدون إعلانات | ✅ | |
| 3 تبويبات | 🟡 | الحالي Home / Layouts / Settings. المطلوب Home / **Games** / Settings → مرحلة 2 |
| Home: حالة الاتصال + بطاقات تخطيطات | 🟡 | ينقصه تقسيم (Standard/Racing/Simulators/Custom) وقائمة ⋮ (Share/Export) |
| تخطيطات: Game controller, Racing 1, Racing 2 | ✅ | |
| شاشة FlightGear (جويستيك + Throttle + HUD) | 🆕 ✅ | انظر القسم 0. تخطيطات الطيران القابلة للتعديل بالمحرر تبقى مرحلة 4 |
| محرر التخطيطات: سحب، إضافة، حذف، تكبير/تصغير، تسمية | ✅ | |
| Undo/Redo، Grid Snap، إعدادات التخطيط ⚙، منزلقات تناظرية بمقبض | ❌ | مرحلة 6 |
| أدوات الطيران (Throttle detent، Rudder ممركز، Toggle/Guarded، Rotary، Gauges) | ❌ | مرحلة 3 |
| نافذة إعدادات التخطيط: ربط بعملية .exe، قفل اتجاه، Up/Down rotation، أزرار الصوت | ❌ | مرحلة 2/6 |
| مكتبة الألعاب + تبديل تلقائي حسب `.exe` | ❌ | مرحلة 2 |
| استيراد/تصدير/مشاركة `.gpprofile` أو QR | ❌ | مرحلة 6 |
| توجيه بالإمالة (accelerometer + low-pass + Recenter) | ✅ | ليس Rotation Vector → تحسين مرحلة 6 |
| اهتزاز: الأزرار + اهتزاز اللعبة | ✅ | ينقص Gyro Haptic و Switch Detent Haptic |
| Sensitivity (افتراضي 60°) / Deadzone / منحنى Linear-Exponential | 🟡 | الـ Deadzone 0–50% ✅؛ المنحنى ❌ |
| WakeLock + ملء الشاشة + لغة AR/EN | ✅ | |
| تحويل التخزين إلى Room | 🟡 | JSON في SharedPreferences يؤدي نفس الغرض |
| معايرة/اختبار الحساسات، About/Licenses | ❌ | مرحلة 6 |

**الخلاصة:** الأساس (اتصال، ذراع Xbox، تخطيطات، محرر، هوية) ✅. الناقص الأكبر: **خانة الألعاب، أدوات الطيران، vJoy، الأمان (PIN/تشفير)، المثبّت**.

---

## 2) FlightGear — نتائج البحث

### 2.1 طرق التحكم (من ويكي FlightGear)
FlightGear كل حالاته «شجرة خصائص» (Property Tree). فيه 3 طرق رسمية للتحكم والقراءة:

| الواجهة | تشغيلها | الاستخدام | رأينا |
|---|---|---|---|
| **Telnet props** | `--telnet=5401` | أوامر نصية: `set /path قيمة` · `get /path` · `ls` · `cd` · `dump` · `run <fgcommand>` · `subscribe /path` (المسار مطلق) | **الأساس للتحكم** — موثّق ومستقر. الويكي نفسه يحذّر أنه لا يصلح لضخ بيانات كثيرة في الزمن الحقيقي، لذا نجمّع الكتابة (لا نرسل القيمة نفسها مرتين) ونقرأ التيليمتري بمعدل 10Hz/1Hz |
| **HTTP + JSON + WebSocket** (واجهة Phi) | `--httpd=5480` | `GET /json/<مسار>` للقراءة، و`ws://…/PropertyListener` لاشتراكات التغيير | **للتيليمتري لاحقاً** (دفع بدل polling). تفاصيل الرسائل تحتاج تحقق على نسخة حقيقية |
| **Generic protocol** | `--generic=socket,out,10,127.0.0.1,5400,tcp,generic_small` | بث دوري لمجموعة خصائص يحددها ملف XML | بديل للتيليمتري السريع (يحتاج ملف XML مخصص) |

أمر التشغيل الذي تعرضه بطاقة FlightGear في برنامج الكمبيوتر: `--httpd=8080 --telnet=5401` (الأول للهاتف مباشرة، والثاني لجسر الكمبيوتر) (تُضاف من المشغّل: *Settings ← Additional Settings*).

### 2.2 اتجاهات القيم (مستنتجة من مثال حقيقي لطيار آلي)
- `elevator` **موجب = أنف لأسفل** (العصا للأمام). لذلك الهاتف يرسل «سحب للخلف = +1» والجسر يعكسها تلقائياً (`invert`).
- `aileron` موجب = ميل لليمين، `rudder` موجب = يمين.
- كل محاور الطيران في `-1..1`، والخانق/الخليط/المكابح في `0..1`.

### 2.3 كتالوج الخصائص (كله من «Aircraft properties reference» في الويكي)
تنبيه رسمي من الويكي: **الخصائص تختلف حسب الطائرة** (مثلاً الـ speedbrake غير موجود في Cessna). لذلك عملنا «Presets» (خفيفة/ركاب/هليكوبتر/مقاتلة) وملف الخصائص قابل للتعديل: `server/astroplay/profiles/flightgear.json`.

**أسطح التحكم** `/controls/flight/…`: `aileron` `elevator` `rudder` · `aileron-trim` `elevator-trim` `rudder-trim` · `flaps` `slats` `spoilers` `speedbrake` · `wing-sweep` `wing-fold` `drag-chute`

**المحركات** `/controls/engines/engine[N]/…` (N من 0): `throttle` `mixture` `propeller-pitch` `magnetos` `starter` `cutoff` `fuel-pump` `ignition` `reverser` `feather` `afterburner` `boost` `WEP` `cowl-flaps-norm` `fire-switch` `fire-bottle-discharge` + `/controls/engines/throttle_idle`

**الهبوط والمكابح** `/controls/gear/…`: `gear-down` `brake-left` `brake-right` `brake-parking` `steering` `tailhook` `tailwheel-lock`

**الكهرباء/APU/الجليد/الوقود**: `/controls/electric/{battery-switch, external-power, APU-generator, avionics[N], engine[N]/generator, engine[N]/bus-tie}` · `/controls/APU/{off-start-run, fire-switch}` · `/controls/anti-ice/{pitot-heat, wing-heat, window-heat, wiper, engine[N]/carb-heat}` · `/controls/fuel/{dump-valve, tank[N]/fuel_selector, tank[N]/boost-pump[N]}` · `/controls/pressurization/{mode, dump, outflow-valve}`

**الإضاءة** `/controls/lighting/…`: `landing-lights` `taxi-light` `nav-lights` `beacon` `strobe` `logo-lights` `turn-off-lights` `formation-lights` + أضواء متدرجة `panel-norm` `instruments-norm` `dome-norm`

**الطيار الآلي — 3 عائلات حسب الطائرة**
1. العام: `/autopilot/locks/{heading, altitude, speed}` (نص الوضع) + `/autopilot/settings/{heading-bug-deg, target-altitude-ft, vertical-speed-fpm, target-agl-ft, target-speed-kt, target-speed-mach}`
2. **IT-AUTOFLIGHT** (طائرات الركاب الحديثة): `/it-autoflight/input/{ap1, ap2, kts-mach, spd-mach, hdg, alt, vs, fpa, bank-limit}`
3. `/controls/autoflight/{autopilot[N]/engage, autothrottle-engage, heading-select, altitude-select, vertical-speed-select, speed-select, mach-select, lateral-mode, vertical-mode}`

**الراديو والملاحة**: `/instrumentation/comm[N]/frequencies/{selected-mhz, standby-mhz}` ⚠ · `/instrumentation/nav[N]/frequencies/{selected-mhz, standby-mhz}` · `/instrumentation/nav[N]/radials/selected-deg` (OBS) · `/instrumentation/adf[N]/frequencies/{selected-khz, standby-khz}` · `/instrumentation/transponder/id-code` ⚠ · tacan

**الكاميرا/المحاكي**: `/sim/current-view/{view-number, field-of-view, pitch-offset-deg, heading-offset-deg}` · `/sim/freeze/master` (إيقاف مؤقت) ⚠ · `run reset` / `run pause` (أوامر fgcommand)

**التيليمتري (قراءة)**: `/velocities/{airspeed-kt, mach, vertical-speed-fps}` · `/position/{altitude-ft, altitude-agl-ft, latitude-deg, longitude-deg}` · `/orientation/{heading-deg, pitch-deg, roll-deg, side-slip-deg, alpha-deg}` · `/accelerations/nlf` (G) · `/engines/engine[N]/{rpm, n1, n2, epr, egt-degf, oil-pressure-psi, oil-temperature-degf, cht-degf, fuel-flow-gph, thrust_lb, running, fire}` · `/consumables/fuel/{total-gal_us, tank[N]/level-gal_us}` · `/gear/gear[N]/{wow, compression-norm}` · الأضواء التحذيرية (FG 2024.1+): `/instrumentation/annunciators/{master-warning/state, master-caution/state, autoflight/ap/enabled, gear/*, engines/*}`

⚠ = شائع لكن يتأكد منه من متصفح الخصائص (`http://localhost:5480/`) حسب الطائرة.

### 2.4 اللي بنيناه فعلاً في هذا التحديث (جانب الكمبيوتر) 🆕
- `server/astroplay/flightgear.py` — `FGBridge`: اتصال telnet تلقائي مع إعادة محاولة، كتابة مجمّعة بدون تكرار، قراءة 30 قيمة تيليمتري (10Hz للسريعة و1Hz للبطيئة)، 8 أنواع ربط: `axis` `toggle` `steps` `knob` `set` `set_text` `swap` `run`.
- `server/astroplay/profiles/flightgear.json` — **94 عنصر تحكم** و**30 قيمة تيليمتري** و4 Presets.
- رسائل جديدة في بروتوكول الهاتف (JSON على WebSocket): `fg` (حدث تحكم) · `fg_sub` (اشتراك تيليمتري) · `fg_profile` (الهاتف يسأل ما المتاح، **بدون** مسارات الخصائص) · والرد `tele` بمعدل 10Hz.
- بطاقة **FlightGear** (بالشعار الرسمي) في واجهة الكمبيوتر: حالة الاتصال، اختيار نوع الطائرة، تفعيل/إيقاف، أمر التشغيل بزر نسخ.
- 11 اختبار جديد (تخطيط الربط، اتجاه الـ elevator، الخانق لكل المحركات، التفاف الـ heading، اتصال حي مع سيرفر FlightGear وهمي، ومن الهاتف إلى FlightGear والعكس).

> الشعار: أيقونة FlightGear الرسمية من مستودعهم (مشروع GPL). أضفنا ملاحظة «لا تبعية ولا رعاية». لو ستنشر تجارياً راجع شروط استخدام علامتهم.

---

## 3) خانة «الألعاب» (Games) — التصميم

**تبويب الألعاب** يستبدل «Layouts» (والتخطيطات تنتقل داخله). كل لعبة = **Profile**:

```json
{
  "id": "flightgear", "name": "FlightGear", "icon": "flightgear.svg",
  "exe": ["fgfs.exe"],               // لو اتفتحت على الكمبيوتر → يتبدّل التخطيط تلقائياً
  "bridge": "flightgear",            // أو "gamepad" / "keyboard"
  "layouts": ["fg-ga", "fg-airliner", "fg-heli"],
  "defaultLayout": "fg-ga"
}
```
- بطاقة اللعبة: شعار + اسم + حالة الجسر (متصل/بانتظار) + عدد التخطيطات + «+ تخطيط».
- الكمبيوتر يراقب العمليات (`fgfs.exe`) ويبلّغ الهاتف `{"t":"game","exe":"fgfs.exe"}` فيعرض اقتراح التبديل (أو يبدّل تلقائياً حسب الإعداد).
- ألعاب لاحقة بنفس الفكرة: Euro/American Truck Simulator، Forza، Assetto Corsa، محاكيات Cemu/Yuzu (Gyro)، Microsoft Flight Simulator (عبر SimConnect) — كلها Profiles تختلف في الـ Bridge فقط.

---

## 4) أدوات التحكم الجديدة (Android)

| الأداة | السلوك | يرسل | يرتبط بـ |
|---|---|---|---|
| **Throttle Slider (Detented)** | عمودي ثابت بدون رجوع، خانات `IDLE / CLIMB / MCT / TOGA / REVERSE` بمغناطيس واهتزاز Detent | `fg throttle 0..1` أو `throttle_detent "TOGA"` | `…/engine[N]/throttle` (الـ REVERSE = قيمة سالبة) |
| **Axis Slider** (Rudder/Steering) | أفقي، **يرجع للمنتصف** عند الرفع (اختياري) | `fg rudder -1..1` | `rudder`, `steering` |
| **Lever** (Mixture/Prop/Flaps/Speedbrake) | عمودي ثابت 0..1، مع Detents اختيارية للفلابس | `fg mixture 0..1` · `fg flaps_steps "2"` | مقابل |
| **Toggle 2-way / 3-way** | مفتاح ثابت، اهتزاز Detent | `fg gear 1` · `fg apu "START"` | Gear, Battery, Lights, APU… |
| **Guarded Switch** | غطاء أمان: ضغطة تفتح الغطاء (3 ث) ثم المفتاح | `fg fire_switch 1` | Engine fire, Fuel dump, APU fire |
| **Rotary Encoder** | دوران لا نهائي + نقرة Push؛ يرسل «عدد الدرجات» | `fg ap_hdg +5` | HDG, ALT, VS, COM/NAV, OBS |
| **Stick/Yoke** (لمس مباشر) | نقطة تتحرك في مربع، ترجع للمركز | `fg aileron`, `fg elevator` @60Hz | `aileron`, `elevator` |
| **Trim Wheel** | عجلة دوارة صغيرة | `fg elevator_trim ±1` | Trim |
| **Gauge / LCD Strip / Annunciator / Artificial Horizon** | عرض فقط من `tele` | — | `ias alt hdg vs rpm fuel master_warning gear_down ap_on …` |

**قاعدة الإرسال:** المحاور المستمرة 30–60Hz فقط عند تغيّرها، والمفاتيح/المقابض بحدث واحد (WebSocket موثوق). التيليمتري 10Hz.

---

## 5) تخطيطات FlightGear الجاهزة (Landscape)

1. **fg-ga (طائرة خفيفة):** يسار: Yoke (لمس) + Rudder أفقي ممركز · وسط: عدادات (IAS/ALT/HDG/VS) + Artificial Horizon + Annunciators (Gear/Warning) · يمين: Throttle + Mixture + Prop · أسفل: Flaps (4 خانات)، Gear، Parking brake، Magnetos 4 مواضع + Starter، Lights (Nav/Strobe/Beacon/Landing)، Trim · علوي: AP (HDG/ALT/VS knobs + ROL/HDG/ALT/VS)، COM1/NAV1 + Swap.
2. **fg-airliner (ركاب/IT-AUTOFLIGHT):** Throttle Quadrant بـ Detents × 2 + Reverser + Speedbrake lever + Flaps detents + FCU (HDG/ALT/V-S/SPD knobs + AP1/AP2/A-THR/Knots-Mach) + APU 3-way + Battery/Avionics/External power + Fire (Guarded) + Gear + Autobrake/Parking.
3. **fg-heli:** Cyclic (Stick) + Collective (Lever) + Pedals (Rudder) + Start/Governor + Lights + عدادات Rotor RPM/Torque.
4. **fg-fighter:** Stick + Throttle/Afterburner + Gear/Tailhook + Airbrake + Master-arm (Guarded) + Weapons release.

---

## 6) خارطة الطريق (مراحل بمعايير قبول)

| المرحلة | المحتوى | معيار القبول |
|---|---|---|
| **0 — الآن** | الـ CI أخضر + Release 1.0.0 (apk + exe) | الملفان ينزلان من GitHub ويتثبتان ويتصلان |
| **1 ✅** | شاشة FlightGear على الهاتف (اتصال مباشر 8080) + جسر FlightGear (الكمبيوتر) + بطاقة + بروتوكول `fg/fg_sub/fg_profile/tele` | تجربة حقيقية: تحريك `rudder` من أداة اختبار يحرّك الطائرة في FG |
| **2** | الأندرويد: تبويب **Games** + Profiles + استقبال `tele` + مراقبة `.exe` + بطارية الجهاز | اختيار FlightGear يفتح تخطيطاً ويرى IAS/ALT حية |
| **3** | أدوات الطيران (القسم 4) + أمان الاقتران: QR JSON موقّع + PIN + انتهاء + تشفير | تخطيط fg-ga يطير بالطائرة من الإقلاع للهبوط |
| **4** | التخطيطات الأربعة + Gauges (Canvas) + تيليمتري عبر WebSocket PropertyListener | 4 طائرات مختلفة تعمل بدون تعديل يدوي للـ Preset |
| **5** | `IControllerBackend` + vJoy + DS4 + SendInput + مثبّت Setup | FlightGear/ألعاب DirectInput ترى 8 محاور و128 زر |
| **6** | Undo/Redo، Grid Snap، إعدادات التخطيط، `.gpprofile` تصدير/استيراد/QR، منحنى Exponential، معايرة، Rotation Vector | — |

---

## 7) برومبت جاهز للمرحلة 2 + 3 (انسخه إلى Claude Code)

```
أنت تعمل على مستودع AstroPlay (Kotlin/Compose للأندرويد في android/، وPython في server/).
اقرأ docs/UPDATES.md وdocs/PROTOCOL.md أولاً. لا تغيّر البروتوكول الثنائي (20 بايت) ولا أسماء الحزم الحالية.

المهمة (الأندرويد):
1) استبدل تبويب Layouts بـ Games: قائمة Profiles (FlightGear أولاً، شعاره من assets) + تخطيطات Gamepad الحالية كـ "Standard".
2) Link.kt: أضف sendJson(), واستقبال {"t":"tele","d":{...}} في Link.tele (SnapshotStateMap)، وطلب fg_profile/fg_sub عند دخول تخطيط FlightGear.
3) عناصر جديدة في LayoutModel/Draw/PadLogic/Editor: ThrottleDetent, AxisSliderCentering, Lever, Toggle(2/3), GuardedToggle, Rotary, Yoke, Gauge, Annunciator — كل عنصر له "bind" = {cid, op}. أحداثها ترسل {"t":"fg","c":cid,"v":value} مع تجميع (لا إرسال بدون تغيّر).
4) تخطيط fg-ga حسب القسم 5 من docs/UPDATES.md.
5) أضف اختبارات JUnit للمنطق (PadLogic/الربط) وحافظ على أن gradlew يبني assembleRelease بنجاح.
قيود: لا مكتبات جديدة ثقيلة، حجم الـ APK < 8MB، كل نص ثنائي اللغة AR/EN (S.t)، والهوية من brand/.
```

---

## 8) المصادر
- FlightGear wiki: *Aircraft properties reference*، *Property Tree Servers*، *Telnet usage*، *Json Properties*، *Integrated Web GUI (Phi)*، *FG-MCP Server* — wiki.flightgear.org
- مكتبة `flightgear-python` (أمثلة telnet و`--telnet=socket,bi,60,localhost,5500,tcp`) — flightgear-python.readthedocs.io
- أمثلة مجتمع لـ `--generic=socket,out,10,127.0.0.1,5400,tcp,generic_small` و`set /controls/...` — GitHub
- بدائل مستقبلية لـ ViGEmBus (متوقف): VIIPER — github.com/Alia5/VIIPER
