package net.abdulrahman.astroplay

/** In-app strings (Arabic is the brand default). Kept in code so the language can be switched live without AppCompat. */
object S {
    fun t(key: String): String = (if (Settings.lang == "ar") ar[key] else en[key]) ?: en[key] ?: key

    fun errorText(code: Int): String = t(when (code) {
        4001 -> "err_token"; 4002 -> "err_version"; 4003 -> "err_full"; 4004 -> "err_driver"; 4010 -> "err_kicked"; else -> "err_unreachable"
    })

    private val en = mapOf(
        "home" to "Home", "layouts" to "Layouts", "settings" to "Settings", "connect" to "Connect", "disconnect" to "Disconnect",
        "not_connected" to "Not connected", "connecting" to "Connecting…", "connected_to" to "Connected to",
        "custom_layouts" to "Custom layouts", "no_custom" to "No custom layouts yet. Create one from the Layouts tab.",
        "layout_game" to "Game controller", "layout_racing1" to "Racing 1", "layout_racing2" to "Racing 2",
        "builtin" to "Built-in", "custom" to "Custom", "new_layout" to "New layout", "delete" to "Delete", "cancel" to "Cancel", "save" to "Save",
        "rename" to "Rename", "add" to "Add", "tilt" to "Tilt steering",
        "ctl_menu" to "Menu", "ctl_view" to "View", "ctl_guide" to "Guide", "ctl_dpad" to "D-pad", "ctl_lstick" to "Left stick", "ctl_rstick" to "Right stick",
        "ctl_lpedal" to "LT pedal", "ctl_rpedal" to "RT pedal", "ctl_recenter" to "Recenter",
        "paused" to "Paused", "resume" to "Resume", "exit" to "Exit", "recenter" to "Recenter steering",
        "haptics" to "Haptic feedback", "haptic_game" to "Game rumble", "haptic_game_sub" to "Vibrate when the game on the PC rumbles", "haptic_buttons" to "Buttons",
        "tilt_title" to "Left/right device rotation", "sensitivity" to "Steering sensitivity", "deadzone" to "Steering deadzone", "invert" to "Invert steering", "default" to "Default",
        "display" to "Display", "opacity" to "Controls opacity", "keep_on" to "Keep screen on while playing", "theme" to "Theme", "system" to "System", "light" to "Light", "dark" to "Dark", "language" to "Language",
        "about" to "About", "about_sub" to "Abdulrahman Studio · no ads, no tracking",
        "device_type" to "Device type", "conn_type" to "Connection type", "how_to" to "How to connect",
        "wifi1" to "Make sure your phone and PC are on the same Wi-Fi network",
        "wifi2" to "Download and open AstroPlay on your PC",
        "wifi3" to "Scan the code shown in the PC app",
        "usb1" to "Turn on Developer options, then USB debugging",
        "usb2" to "Plug the phone into the PC with a USB cable and accept the prompt",
        "usb3" to "Open AstroPlay on the PC and wait for “USB tunnel active”",
        "usb4" to "Scan the code once (first time only), then tap Connect",
        "scan" to "Scan code", "scan_prompt" to "Point the camera at the code in the PC app", "reconnect" to "Reconnect to", "manual" to "Or paste the pairing link",
        "bad_qr" to "This is not a AstroPlay code",
        "err_token" to "Wrong pairing code. Scan the code from the PC again.", "err_version" to "App and PC versions do not match. Update both.",
        "err_full" to "The PC already has 4 controllers connected.", "err_driver" to "The PC could not create a virtual controller. Install the ViGEmBus driver.",
        "err_kicked" to "Disconnected from the PC.", "err_unreachable" to "Could not reach the PC. Check the network, the firewall and that the PC app is open.",
        "flightgear" to "FlightGear", "fg_sub" to "Wireless joystick & essential cockpit controls", "fg_ip" to "PC IP", "fg_port" to "Port",
        "fg_connect" to "Connect", "fg_disconnect" to "Disconnect", "fg_connected" to "Connected", "fg_connecting" to "Connecting… (auto-reconnect)", "fg_disconnected" to "Disconnected",
        "fg_fly" to "Start flying", "fg_settings" to "FlightGear settings", "fg_invert" to "Invert pitch (Y)", "fg_sens" to "Stick sensitivity", "fg_dead" to "Stick deadzone", "fg_haptic" to "Haptic feedback",
        "fg_how" to "Start FlightGear with the web server enabled (launcher: Settings > Additional Settings):",
        "fg_fw" to "Allow FlightGear in Windows Firewall (private network), then enter the PC IP shown in the AstroPlay PC app.",
        "fg_note" to "FlightGear is an independent open-source project; its logo belongs to its authors. No affiliation or endorsement.",
    )

    private val ar = mapOf(
        "home" to "الرئيسية", "layouts" to "التخطيطات", "settings" to "الإعدادات", "connect" to "اتصال", "disconnect" to "قطع الاتصال",
        "not_connected" to "غير متصل", "connecting" to "جارٍ الاتصال…", "connected_to" to "متصل بـ",
        "custom_layouts" to "تخطيطاتي", "no_custom" to "لا توجد تخطيطات خاصة بعد. أنشئ واحداً من تبويب التخطيطات.",
        "layout_game" to "ذراع تحكم", "layout_racing1" to "سباق ١", "layout_racing2" to "سباق ٢",
        "builtin" to "جاهز", "custom" to "مخصص", "new_layout" to "تخطيط جديد", "delete" to "حذف", "cancel" to "إلغاء", "save" to "حفظ",
        "rename" to "إعادة تسمية", "add" to "إضافة", "tilt" to "التوجيه بالإمالة",
        "ctl_menu" to "قائمة", "ctl_view" to "عرض", "ctl_guide" to "Xbox", "ctl_dpad" to "الأسهم", "ctl_lstick" to "العصا اليسرى", "ctl_rstick" to "العصا اليمنى",
        "ctl_lpedal" to "دواسة LT", "ctl_rpedal" to "دواسة RT", "ctl_recenter" to "إعادة التمركز",
        "paused" to "إيقاف مؤقت", "resume" to "متابعة", "exit" to "خروج", "recenter" to "إعادة تمركز المقود",
        "haptics" to "الاهتزاز", "haptic_game" to "اهتزاز اللعبة", "haptic_game_sub" to "يهتز الهاتف عندما تهتز الذراع في اللعبة", "haptic_buttons" to "الأزرار",
        "tilt_title" to "إمالة الجهاز يميناً ويساراً", "sensitivity" to "حساسية التوجيه", "deadzone" to "المنطقة الميتة", "invert" to "عكس اتجاه التوجيه", "default" to "الافتراضي",
        "display" to "العرض", "opacity" to "شفافية الأزرار", "keep_on" to "إبقاء الشاشة مضاءة أثناء اللعب", "theme" to "المظهر", "system" to "تلقائي", "light" to "فاتح", "dark" to "داكن", "language" to "اللغة",
        "about" to "حول", "about_sub" to "استوديو عبدالرحمن · بلا إعلانات ولا تتبّع",
        "device_type" to "نوع الجهاز", "conn_type" to "نوع الاتصال", "how_to" to "طريقة الاتصال",
        "wifi1" to "تأكد أن الهاتف والكمبيوتر على نفس شبكة Wi-Fi",
        "wifi2" to "نزّل AstroPlay على الكمبيوتر وافتحه",
        "wifi3" to "امسح الكود الظاهر في برنامج الكمبيوتر",
        "usb1" to "فعّل «خيارات المطور» ثم «تصحيح USB»",
        "usb2" to "وصّل الهاتف بالكمبيوتر بكابل USB واقبل نافذة السماح",
        "usb3" to "افتح AstroPlay على الكمبيوتر وانتظر ظهور «نفق USB يعمل»",
        "usb4" to "امسح الكود مرة واحدة (أول مرة فقط) ثم اضغط اتصال",
        "scan" to "مسح الكود", "scan_prompt" to "وجّه الكاميرا نحو الكود في برنامج الكمبيوتر", "reconnect" to "إعادة الاتصال بـ", "manual" to "أو الصق رابط الاقتران",
        "bad_qr" to "هذا ليس كود AstroPlay",
        "err_token" to "كود الاقتران غير صحيح. امسح الكود من الكمبيوتر مرة أخرى.", "err_version" to "إصدار التطبيق لا يطابق إصدار الكمبيوتر. حدّث الاثنين.",
        "err_full" to "الكمبيوتر لديه ٤ أذرع متصلة بالفعل.", "err_driver" to "تعذّر إنشاء ذراع افتراضية على الكمبيوتر. ثبّت تعريف ViGEmBus.",
        "err_kicked" to "تم فصلك من الكمبيوتر.", "err_unreachable" to "تعذّر الوصول للكمبيوتر. تأكد من الشبكة وجدار الحماية وأن برنامج الكمبيوتر مفتوح.",
        "flightgear" to "FlightGear", "fg_sub" to "جويستيك لاسلكي وأدوات قمرة القيادة الأساسية", "fg_ip" to "عنوان الكمبيوتر", "fg_port" to "المنفذ",
        "fg_connect" to "اتصال", "fg_disconnect" to "قطع الاتصال", "fg_connected" to "متصل", "fg_connecting" to "جارٍ الاتصال… (إعادة اتصال تلقائية)", "fg_disconnected" to "غير متصل",
        "fg_fly" to "ابدأ الطيران", "fg_settings" to "إعدادات FlightGear", "fg_invert" to "عكس الـ Pitch (محور Y)", "fg_sens" to "حساسية العصا", "fg_dead" to "المنطقة الميتة للعصا", "fg_haptic" to "الاهتزاز",
        "fg_how" to "شغّل FlightGear مع تفعيل خادم الويب (من المشغّل: Settings ← Additional Settings):",
        "fg_fw" to "اسمح لـ FlightGear في جدار حماية ويندوز (الشبكة الخاصة)، ثم اكتب عنوان الكمبيوتر الظاهر في برنامج AstroPlay.",
        "fg_note" to "FlightGear مشروع مفتوح المصدر مستقل، وشعاره لأصحابه. لا توجد أي تبعية أو رعاية.",
    )
}
