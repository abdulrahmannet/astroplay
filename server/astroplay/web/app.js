/* AstroPlay PC UI — vanilla JS, no dependencies. Talks to the local AstroPlay process over /api/*. */
(() => {
  "use strict";
  const SECRET = document.querySelector('meta[name="astroplay-secret"]').content;

  const T = {
    ar: {
      connect: "اتصال", devices: "الأجهزة المتصلة", version: "الإصدار", settings: "الإعدادات",
      scan_wifi: "افتح AstroPlay على هاتفك واختر Wi-Fi ثم امسح الكود. يجب أن يكون الهاتف والكمبيوتر على نفس الشبكة.",
      scan_usb: "وصّل الهاتف بكابل USB، ثم افتح AstroPlay واختر USB وامسح الكود (مرة واحدة فقط).",
      usb_steps: ["فعّل «خيارات المطور» ثم «تصحيح USB» على الهاتف.", "وصّل الكابل واقبل نافذة السماح بالتصحيح.", "سيتم تفعيل النفق تلقائياً (أو اضغط «تفعيل الآن»).", "في التطبيق: اختر USB ثم اضغط اتصال."],
      usb_check: "تحقق من الكابل", usb_found: "تم اكتشاف الهاتف عبر الكابل", usb_none: "لم يُكتشف أي هاتف. جرّب كابلاً آخر أو منفذاً آخر.",
      no_devices: "لا توجد أجهزة متصلة بعد", no_devices_hint: "عند اتصال الهاتف سيظهر هنا مع زمن الاستجابة وحالة الأزرار مباشرة.",
      pad: "الذراع", disconnect: "قطع الاتصال", rumble: "اختبار الاهتزاز", rename: "إعادة تسمية", rename_t: "اسم الجهاز",
      copy: "نسخ", copy_addr: "نسخ العنوان", copy_link: "نسخ رابط الاقتران", copied: "تم النسخ", adapter: "بطاقة الشبكة",
      fw_hint: "إن لم يتصل الهاتف، اسمح للبرنامج في جدار حماية ويندوز (الشبكات الخاصة).", fw_btn: "إرشادات جدار الحماية",
      fw_title: "السماح في جدار حماية ويندوز", fw_body: "شغّل موجّه الأوامر كمسؤول (Run as administrator) والصق الأمر التالي، أو افتح إعدادات الجدار وأضف استثناءً للمنافذ:",
      fw_open: "فتح إعدادات الجدار", language: "اللغة", theme: "المظهر", light: "فاتح", dark: "داكن", system: "تلقائي",
      autostart: "التشغيل مع ويندوز (في الخلفية)", usb_auto: "تفعيل نفق USB تلقائياً عند توصيل الهاتف",
      new_code: "كود اقتران جديد", new_code_note: "سيحتاج كل هاتف إلى مسح الكود من جديد. متابعة؟",
      quit: "إغلاق البرنامج", quit_note: "سيتم فصل جميع الأجهزة. متابعة؟", close: "إغلاق", save: "حفظ", cancel: "إلغاء", log: "سجل النشاط",
      driver_missing: "تعريف ViGEmBus غير مثبت", driver_body: "هذا التعريف يجعل ويندوز يرى هاتفك كذراع Xbox 360 حقيقية. يحتاج التثبيت موافقة المسؤول مرة واحدة.",
      install_driver: "تثبيت التعريف", recheck: "إعادة الفحص", driver_started: "بدأ التثبيت… عند انتهائه اضغط «إعادة الفحص».",
      adb_missing: "أداة ADB غير موجودة", install_adb: "تنزيل ADB (حوالي 7 ميغابايت)", adb_running: "جارٍ التنزيل…",
      phone_found: "تم اكتشاف الهاتف", no_phone: "لم يُكتشف هاتف", unauthorized: "اقبل نافذة «السماح بتصحيح USB» على الهاتف",
      tunnel_on: "نفق USB يعمل", tunnel_off: "نفق USB غير مفعّل", setup_usb: "تفعيل الآن",
      closed: "تم إغلاق البرنامج. يمكنك إغلاق هذه النافذة.",
      check_updates: "فحص التحديثات", up_to_date: "أنت على آخر إصدار", new_version: "يوجد إصدار جديد", update_fail: "تعذّر فحص التحديثات",
      fg_sub: "ريموت مخصص لمحاكي الطيران", fg_on: "متصل بـ FlightGear", fg_wait: "بانتظار تشغيل FlightGear…", fg_off: "الربط متوقف",
      fg_how: "شغّل FlightGear بهذه الخيارات من المشغّل:", fg_path: "Settings → Additional Settings", fg_preset: "نوع الطائرة", fg_enable: "تفعيل الربط",
      fg_note: "FlightGear مشروع مفتوح المصدر مستقل، وشعاره لأصحابه. لا توجد أي تبعية أو رعاية.",
      fg_adv: "إعدادات متقدمة (المنافذ)", fg_http: "منفذ HTTP", fg_tel: "منفذ Telnet", fg_apply: "تطبيق", fg_phi: "فتح خريطة Phi",
      fg_phi_hint: "تعمل عندما يكون FlightGear مشغّلاً.",
      fg_http_warn: "FlightGear متصل عبر Telnet لكن خادم الويب (HTTP) لا يستجيب، والهاتف يحتاجه. شغّل FlightGear بالخيار httpd كما هو موضّح، أو سمح بالمنفذ في جدار الحماية.",
      fg_fw_btn: "إرشادات الجدار للمنفذ", fg_preset_why: "يغيّر عدد المحركات وعائلة الطيار الآلي التي يستخدمها الجسر:",
    },
    en: {
      connect: "Connect", devices: "Connected devices", version: "Version", settings: "Settings",
      scan_wifi: "Open AstroPlay on your phone, choose Wi-Fi and scan the code. Phone and PC must be on the same network.",
      scan_usb: "Plug the phone in with a USB cable, then open AstroPlay, choose USB and scan the code (first time only).",
      usb_steps: ["Enable Developer options, then USB debugging on the phone.", "Plug in the cable and accept the debugging prompt.", "The tunnel is enabled automatically (or press “Enable now”).", "In the app: choose USB, then tap Connect."],
      usb_check: "Check cable", usb_found: "Phone detected over the cable", usb_none: "No phone detected. Try another cable or port.",
      no_devices: "No devices connected yet", no_devices_hint: "When a phone connects it shows up here with its latency and live button state.",
      pad: "Pad", disconnect: "Disconnect", rumble: "Rumble test", rename: "Rename", rename_t: "Device name",
      copy: "Copy", copy_addr: "Copy address", copy_link: "Copy pairing link", copied: "Copied", adapter: "Network adapter",
      fw_hint: "If the phone can't connect, allow the app in Windows Firewall (private networks).", fw_btn: "Firewall help",
      fw_title: "Allow in Windows Firewall", fw_body: "Open a Command Prompt as administrator and paste this command, or open the firewall settings and add an exception for the ports:",
      fw_open: "Open firewall settings", language: "Language", theme: "Theme", light: "Light", dark: "Dark", system: "System",
      autostart: "Start with Windows (in background)", usb_auto: "Enable the USB tunnel automatically when a phone is plugged in",
      new_code: "New pairing code", new_code_note: "Every phone will need to scan the code again. Continue?",
      quit: "Quit AstroPlay", quit_note: "All devices will be disconnected. Continue?", close: "Close", save: "Save", cancel: "Cancel", log: "Activity log",
      driver_missing: "ViGEmBus driver is not installed", driver_body: "This driver lets Windows see your phone as a real Xbox 360 controller. Installing needs administrator approval once.",
      install_driver: "Install driver", recheck: "Check again", driver_started: "Installing… when it finishes press “Check again”.",
      adb_missing: "ADB not found", install_adb: "Download ADB (about 7 MB)", adb_running: "Downloading…",
      phone_found: "Phone detected", no_phone: "No phone detected", unauthorized: "Accept the “Allow USB debugging” prompt on the phone",
      tunnel_on: "USB tunnel active", tunnel_off: "USB tunnel off", setup_usb: "Enable now",
      closed: "AstroPlay has exited. You can close this window.",
      check_updates: "Check for updates", up_to_date: "You are on the latest version", new_version: "A new version is available", update_fail: "Could not check for updates",
      fg_sub: "Custom remotes for the flight simulator", fg_on: "Connected to FlightGear", fg_wait: "Waiting for FlightGear to start…", fg_off: "Bridge disabled",
      fg_how: "Start FlightGear with these options from the launcher:", fg_path: "Settings → Additional Settings", fg_preset: "Aircraft type", fg_enable: "Enable bridge",
      fg_note: "FlightGear is an independent open-source project; its logo belongs to its authors. No affiliation or endorsement.",
      fg_adv: "Advanced (ports)", fg_http: "HTTP port", fg_tel: "Telnet port", fg_apply: "Apply", fg_phi: "Open Phi map",
      fg_phi_hint: "Works while FlightGear is running.",
      fg_http_warn: "FlightGear is connected over Telnet but its web server (HTTP) is not answering, and the phone needs it. Start FlightGear with the httpd option shown here, or allow the port in the firewall.",
      fg_fw_btn: "Firewall help for this port", fg_preset_why: "Changes the number of engines and the autopilot family the bridge uses:",
    },
  };

  const B = { DU: 1, DD: 2, DL: 4, DR: 8, START: 16, BACK: 32, L3: 64, R3: 128, LB: 256, RB: 512, GUIDE: 1024, A: 4096, B: 8192, X: 16384, Y: 32768 };
  const BAR = 62;                       // width of the LT/RT bars in the live preview

  let S = null;
  const ui = { mode: "wifi", modal: false, rename: null, fw: false, sig: "", fails: 0 };

  const $ = (s, r = document) => r.querySelector(s);
  const lang = () => (S ? S.settings.lang : "ar");
  const t = (k) => (T[lang()] && T[lang()][k]) ?? T.en[k] ?? k;
  const nf = (n) => String(n);          // Western digits everywhere (same as the phone app)
  const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  const ic = (n) => `<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${(window.ICONS || {})[n] || ""}</svg>`;
  const ltr = (s) => `<span class="tech-num" dir="ltr">${esc(s)}</span>`;

  async function api(path, body) {
    const r = await fetch("/api/" + path, {
      method: body === undefined ? "GET" : "POST",
      headers: { "X-AstroPlay": SECRET, "Content-Type": "application/json" },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
    if (!r.ok) throw new Error(String(r.status));
    return r.json();
  }

  let toastTimer;
  function toast(msg) {
    const el = $("#toast");
    el.innerHTML = `<span>${esc(msg)}</span>`;
    el.classList.add("show");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.remove("show"), 2000);
  }
  async function copy(text) { try { await navigator.clipboard.writeText(text); toast(t("copied")); } catch (e) { toast(text); } }

  // ---------------------------------------------------------------- small parts
  function chip(kind, text, icon) {
    return `<span class="chip ${kind}">${icon ? ic(icon) : '<span class="dot"></span>'}<span>${text}</span></span>`;
  }
  const pingKind = (ms) => (ms == null ? "" : ms < 25 ? "ok" : ms <= 60 ? "warn" : "bad");

  function driverBanner() {
    if (S.driver.ok) return "";
    const task = S.task.driver_install || "";
    return `<section class="card banner"><h3>${t("driver_missing")}</h3><p class="muted">${t("driver_body")}</p>
      ${task === "started" ? `<p style="margin-top:8px">${t("driver_started")}</p>` : ""}
      ${task.startsWith("error") ? `<p class="tech-num" style="margin-top:8px">${esc(task)}</p>` : ""}
      <div class="row" style="margin-top:12px">
        <button class="btn" data-act="install_driver">${ic("download")}${t("install_driver")}</button>
        <button class="btn ghost" data-act="recheck_driver">${t("recheck")}</button></div></section>`;
  }

  function usbPanel() {
    const u = S.usb, task = S.task.adb_install || "";
    let h = `<div class="panel-usb" style="margin-top:12px"><div class="row">`;
    h += u.adb ? chip("ok", "ADB") : chip("warn", t("adb_missing"));
    if (u.adb) {
      h += u.devices.length ? chip("ok", t("phone_found")) : chip("warn", u.unauthorized ? t("unauthorized") : t("no_phone"));
      h += u.reversed ? chip("ok", t("tunnel_on")) : chip("warn", t("tunnel_off"));
    }
    h += `</div><div class="row">`;
    if (!u.adb) {
      h += `<button class="btn" data-act="install_adb" ${task === "running" ? "disabled" : ""}>${ic("download")}${task === "running" ? t("adb_running") : t("install_adb")}</button>`;
    } else if (u.devices.length && !u.reversed) {
      h += `<button class="btn" data-act="usb_setup">${ic("usb")}${t("setup_usb")}</button>`;
    }
    h += `<button class="btn ghost small" data-act="usb_check">${ic("usb")}${t("usb_check")}</button></div>`;
    if (task.startsWith("error")) h += `<p class="tech-num muted">${esc(task)}</p>`;
    h += `<ol class="steps">${t("usb_steps").map((s) => `<li>${s}</li>`).join("")}</ol></div>`;
    return h;
  }

  function connectCard() {
    const q = S.qr;
    const qr = `<svg viewBox="0 0 ${q.size} ${q.size}" shape-rendering="crispEdges" role="img" aria-label="QR"><path d="${q.d}"/></svg>`;
    const adapters = S.ips.length > 1
      ? `<select data-act="ip" aria-label="${t("adapter")}">${S.ips.map((i) => `<option value="${esc(i.ip)}" ${i.ip === S.ip ? "selected" : ""}>${esc(i.ip)} — ${esc(i.name)}</option>`).join("")}</select>` : "";
    return `<section class="card"><h2>${t("connect")}</h2>
      <div class="seg" role="group">
        <button data-act="mode" data-v="wifi" aria-pressed="${ui.mode === "wifi"}">${ic("wifi")}<span class="brand-en">Wi-Fi</span></button>
        <button data-act="mode" data-v="usb" aria-pressed="${ui.mode === "usb"}">${ic("usb")}<span class="brand-en">USB</span></button>
      </div>
      <p class="muted" style="margin-top:12px">${t(ui.mode === "wifi" ? "scan_wifi" : "scan_usb")}</p>
      ${ui.mode === "usb" ? usbPanel() : ""}
      <div class="qr">${qr}</div>
      <div class="addr"><span class="addr-box tech-num" dir="ltr">${esc(S.ip)}:${S.ws_port}</span>
        <button class="icon-btn" data-act="copy_addr" title="${t("copy_addr")}" aria-label="${t("copy_addr")}">${ic("copy")}</button>
        <button class="btn ghost small" data-act="copy_link">${t("copy_link")}</button></div>
      ${adapters ? `<div style="margin-top:8px">${adapters}</div>` : ""}
      ${ui.mode === "wifi" ? `<div class="fw"><p class="muted">${t("fw_hint")}</p><button class="btn ghost small" data-act="fw">${t("fw_btn")}</button></div>` : ""}
    </section>`;
  }

  function footerCard() {
    const L = S.settings;
    const dev = S.version.includes("dev");
    return `<section class="card footer">
      <div class="row">${ic("info")}<span class="muted">${t("version")}</span>${ltr(dev ? "dev" : "v" + S.version)}
        <span class="grow"></span>
        <button class="btn ghost small" data-act="update">${t("check_updates")}</button>
        <button class="icon-btn" data-act="settings" title="${t("settings")}" aria-label="${t("settings")}">${ic("settings")}</button></div>
      <div class="field"><span>${t("theme")}</span>${seg("theme", [["light", t("light"), "sun"], ["dark", t("dark"), "moon"], ["system", t("system"), "monitor"]], L.theme)}</div>
      <div class="field"><span>${t("autostart")}</span><button class="switch" role="switch" data-act="toggle" data-k="autostart" aria-checked="${L.autostart}"></button></div>
    </section>`;
  }

  function padSvg(id) {
    const c = (k, x, y, r, label) => `<g><circle class="p" id="${id}-${k}" cx="${x}" cy="${y}" r="${r}"/>${label ? `<text x="${x}" y="${y}">${label}</text>` : ""}</g>`;
    const r = (k, x, y, w, h, label) => `<g><rect class="p" id="${id}-${k}" x="${x}" y="${y}" width="${w}" height="${h}" rx="${h / 2}"/>${label ? `<text x="${x + w / 2}" y="${y + h / 2}">${label}</text>` : ""}</g>`;
    const lab = (x, y, s) => `<text class="lbl" x="${x}" y="${y}">${s}</text>`;
    return `<svg class="live" viewBox="0 0 340 170" dir="ltr" aria-hidden="true">
      <rect class="p" x="22" y="4" width="${BAR}" height="7" rx="3.5"/><rect class="bar" id="${id}-lt" x="22" y="4" width="0" height="7" rx="3.5"/>${lab(22 + BAR + 12, 8, "LT")}
      <rect class="p" x="${340 - 22 - BAR}" y="4" width="${BAR}" height="7" rx="3.5"/><rect class="bar" id="${id}-rt" x="${340 - 22 - BAR}" y="4" width="0" height="7" rx="3.5"/>${lab(340 - 22 - BAR - 12, 8, "RT")}
      ${r("LB", 22, 16, 66, 16, "LB")}${r("RB", 252, 16, 66, 16, "RB")}
      ${c("L3", 92, 90, 26)}<circle class="stick" id="${id}-ls" cx="92" cy="90" r="11"/>
      ${c("R3", 208, 112, 26)}<circle class="stick" id="${id}-rs" cx="208" cy="112" r="11"/>
      ${c("DU", 40, 84, 8)}${c("DD", 40, 118, 8)}${c("DL", 23, 101, 8)}${c("DR", 57, 101, 8)}
      ${c("Y", 286, 70, 11, "Y")}${c("A", 286, 104, 11, "A")}${c("X", 268, 87, 11, "X")}${c("B", 304, 87, 11, "B")}
      ${c("BACK", 138, 62, 8)}${c("GUIDE", 170, 62, 9)}${c("START", 202, 62, 8)}
      ${lab(138, 78, "View")}${lab(170, 79, "Home")}${lab(202, 78, "Menu")}</svg>`;
  }

  function devHtml(c) {
    const usb = c.mode === "usb";
    const renamed = c.device && c.device !== c.name;
    return `<div class="dev" data-id="${c.id}"><div class="dev-main">
      <div class="dev-info">
        <div class="dev-top">${ic("smartphone")}<div class="grow">
          <div class="dev-name">${esc(c.name)}</div>
          ${renamed ? `<div class="muted small">${esc(c.device)}</div>` : ""}
          <div class="ip">${ltr(c.ip)}</div></div></div>
        <div class="pills">
          ${chip("ok", `${t("pad")} ${nf(c.pad)}`)}
          <span class="chip">${ic(usb ? "usb" : "wifi")}<span class="brand-en">${usb ? "USB" : "Wi-Fi"}</span></span>
          <span class="chip" id="d${c.id}-tr"></span><span class="chip" id="d${c.id}-rtt"></span><span class="chip" id="d${c.id}-pps"></span></div>
        <div class="dev-actions">
          <button class="btn ghost small" data-act="rumble" data-id="${c.id}">${ic("vibrate")}${t("rumble")}</button>
          <button class="btn ghost small" data-act="rename" data-id="${c.id}" data-name="${esc(c.name)}">${ic("pencil")}${t("rename")}</button>
          <button class="btn ghost small danger" data-act="kick" data-id="${c.id}">${ic("unplug")}${t("disconnect")}</button></div>
      </div>
      <div class="dev-preview">${padSvg("d" + c.id)}</div></div></div>`;
  }

  function devicesCard() {
    const body = S.clients.length
      ? S.clients.map(devHtml).join("")
      : `<div class="empty">${ic("smartphone")}<strong>${t("no_devices")}</strong><span>${t("no_devices_hint")}</span></div>`;
    return `<section class="card grow-card"><h2>${t("devices")}</h2>${body}</section>`;
  }

  function fgCard() {
    const f = S.fg;
    if (!f) return "";
    const on = f.enabled && f.connected;
    const kind = (ok, enabled) => (!enabled ? "" : ok === true ? "ok" : ok === false ? "warn" : "");
    const pr = f.presets[f.preset] || Object.values(f.presets)[0] || {};
    const desc = lang() === "ar" ? pr.desc_ar : pr.desc_en;
    return `<section class="card"><div class="fg-head"><img src="flightgear.svg" alt="FlightGear" width="44" height="44">
        <div class="grow"><h2 style="margin:0">FlightGear</h2><div class="muted">${t("fg_sub")}</div></div>
        ${chip(on ? "ok" : "warn", on ? t("fg_on") : f.enabled ? t("fg_wait") : t("fg_off"))}</div>
      <div class="pills" style="margin-bottom:8px">
        ${chip(kind(f.http_ok, f.enabled), `HTTP :${f.http_port}`)}${chip(kind(f.telnet_ok, f.enabled), `Telnet :${f.telnet_port}`)}</div>
      <div class="field"><span>${t("fg_enable")}</span><button class="switch" role="switch" data-act="fg_toggle" aria-checked="${f.enabled}"></button></div>
      <div class="field col-field"><div class="row" style="justify-content:space-between;width:100%"><span>${t("fg_preset")}</span>
        <select data-act="fg_preset">${Object.entries(f.presets).map(([k, p]) => `<option value="${esc(k)}" ${k === f.preset ? "selected" : ""}>${esc(p.name)}</option>`).join("")}</select></div>
        <p class="muted small">${t("fg_preset_why")} ${esc(desc || "")}</p></div>
      ${f.enabled && f.telnet_ok && f.http_ok === false ? `<p class="note-warn">${t("fg_http_warn")}</p>` : ""}
      <p class="muted" style="margin-top:8px">${t("fg_how")} <span class="pill-ltr" dir="ltr">${esc(t("fg_path"))}</span></p>
      <div class="codebox" dir="ltr"><code>${esc(f.args)}</code>
        <button class="btn ghost small" data-act="fg_copy">${ic("copy")}${t("copy")}</button></div>
      <details class="adv"><summary>${t("fg_adv")}</summary>
        <div class="row" style="margin-top:8px"><label class="muted">${t("fg_http")} <input type="number" min="1" max="65535" id="fg-http" value="${f.http_port}"></label>
          <label class="muted">${t("fg_tel")} <input type="number" min="1" max="65535" id="fg-tel" value="${f.telnet_port}"></label>
          <button class="btn ghost small" data-act="fg_ports">${t("fg_apply")}</button></div></details>
      <div class="row" style="margin-top:10px"><button class="btn ghost small" data-act="fg_fw">${t("fg_fw_btn")}</button><button class="btn ghost small" data-act="fg_phi" ${f.http_ok ? "" : "disabled"}>${ic("monitor")}${t("fg_phi")}</button>
        ${f.http_ok ? "" : `<span class="muted small">${t("fg_phi_hint")}</span>`}</div>
      <hr class="soft"><p class="muted tiny">${t("fg_note")}</p></section>`;
  }

  function seg(key, opts, cur) {
    return `<div class="seg" role="group">${opts.map(([v, label, icon]) =>
      `<button data-act="set" data-k="${key}" data-v="${v}" aria-pressed="${cur === v}">${icon ? ic(icon) : ""}${label}</button>`).join("")}</div>`;
  }
  const sw = (key, on) => `<button class="switch" role="switch" data-act="toggle" data-k="${key}" aria-checked="${on}"></button>`;

  function settingsModal() {
    const L = S.settings;
    return `<div class="scrim" data-act="scrim"><div class="card modal" role="dialog" aria-modal="true">
      <h2>${t("settings")}</h2>
      <div class="field"><span>${t("language")}</span>${seg("lang", [["ar", "العربية"], ["en", "English"]], L.lang)}</div>
      <div class="field"><span>${t("usb_auto")}</span>${sw("usb_auto", L.usb_auto)}</div>
      <div class="field"><span>${t("new_code")}</span><button class="btn ghost small" data-act="regen">${ic("rotate-ccw")}</button></div>
      <h2 style="margin-top:16px;font-size:1.05em">${t("log")}</h2>
      <pre class="log">${esc(S.log.join("\n"))}</pre>
      <div class="row" style="margin-top:16px;justify-content:space-between">
        <button class="btn ghost danger" data-act="quit">${t("quit")}</button>
        <button class="btn" data-act="close">${t("close")}</button></div></div></div>`;
  }

  function renameModal() {
    return `<div class="scrim" data-act="scrim"><div class="card modal small-modal" role="dialog" aria-modal="true">
      <h2>${t("rename_t")}</h2><input id="rename-input" class="text-input" maxlength="30" value="${esc(ui.rename.name)}">
      <div class="row" style="margin-top:14px;justify-content:flex-end"><button class="btn ghost" data-act="rename_cancel">${t("cancel")}</button><button class="btn" data-act="rename_save">${t("save")}</button></div></div></div>`;
  }

  function fwModal() {
    return `<div class="scrim" data-act="scrim"><div class="card modal" role="dialog" aria-modal="true">
      <h2>${t("fw_title")}</h2><p class="muted">${t("fw_body")}</p>
      <div class="codebox" dir="ltr"><code class="wrap">${esc(ui.fw === "fg" ? S.fg.fw_cmd : S.firewall_cmd)}</code></div>
      <div class="row" style="margin-top:14px;justify-content:space-between"><button class="btn ghost" data-act="fw_copy">${ic("copy")}${t("copy_addr")}</button>
        <span class="row"><button class="btn ghost" data-act="fw_open">${t("fw_open")}</button><button class="btn" data-act="close">${t("close")}</button></span></div></div></div>`;
  }

  // ---------------------------------------------------------------- render
  function applyTheme() {
    const L = S.settings, el = document.documentElement;
    el.lang = L.lang;
    el.dir = L.lang === "ar" ? "rtl" : "ltr";
    el.dataset.theme = L.theme === "system" ? (matchMedia("(prefers-color-scheme: dark)").matches ? "dark" : "light") : L.theme;
    const m = document.querySelector('meta[name="theme-color"]');                 // colours the window title bar in Edge/Chrome app mode
    if (m) m.content = el.dataset.theme === "dark" ? "#20212B" : "#F6F1E9";
  }

  function signature() {
    return JSON.stringify([S.settings, S.ips, S.ip, S.uri, S.driver, S.usb, S.task, S.firewall_cmd,
      S.fg && [S.fg.enabled, S.fg.connected, S.fg.preset, S.fg.http_ok, S.fg.http_port, S.fg.telnet_port],
      S.clients.map((c) => [c.id, c.name, c.device, c.mode, c.pad]), ui.mode, ui.modal, ui.fw, ui.rename && 1, ui.modal ? S.log : 0]);
  }

  function render() {
    applyTheme();
    $("#app").innerHTML = `<div class="shell"><div class="col">${driverBanner()}${connectCard()}${footerCard()}</div>
      <div class="col">${devicesCard()}${fgCard()}</div></div>${ui.modal ? settingsModal() : ""}${ui.fw ? fwModal() : ""}${ui.rename ? renameModal() : ""}`;
    if (ui.rename) { const i = $("#rename-input"); if (i) { i.focus(); i.select(); } }
  }

  function updateLive() {
    for (const c of S.clients) {
      const id = "d" + c.id;
      const set = (k, on) => { const e = document.getElementById(`${id}-${k}`); if (e) e.classList.toggle("on", !!on); };
      const txt = (k, v, kind) => { const e = document.getElementById(`${id}-${k}`); if (!e) return; if (e.textContent !== v) e.textContent = v; if (kind !== undefined) e.className = "chip tech-num " + kind; };
      txt("tr", c.transport === "udp" ? "UDP" : "WS", "");
      txt("rtt", c.rtt == null ? "– ms" : `${c.rtt} ms`, pingKind(c.rtt));
      txt("pps", `${c.pps} Hz`, "");
      const i = c.input || { b: 0, lt: 0, rt: 0, lx: 0, ly: 0, rx: 0, ry: 0 };
      for (const k of Object.keys(B)) set(k, i.b & B[k]);
      const w = (k, v) => { const e = document.getElementById(`${id}-${k}`); if (e) e.setAttribute("width", String((v / 255) * BAR)); };
      w("lt", i.lt); w("rt", i.rt);
      const mv = (k, cx, cy, x, y) => { const e = document.getElementById(`${id}-${k}`); if (e) { e.setAttribute("cx", String(cx + (x / 32768) * 14)); e.setAttribute("cy", String(cy - (y / 32768) * 14)); } };
      mv("ls", 92, 90, i.lx, i.ly); mv("rs", 208, 112, i.rx, i.ry);
    }
  }

  // ---------------------------------------------------------------- actions
  async function refresh() { S = await api("state"); ui.sig = signature(); render(); updateLive(); }

  document.addEventListener("click", async (e) => {
    const el = e.target.closest("[data-act]");
    if (!el || !S) return;
    const a = el.dataset.act;
    if (a === "scrim" && e.target !== el) return;
    try {
      if (a === "mode") { ui.mode = el.dataset.v; render(); }
      else if (a === "copy_addr") await copy(`${S.ip}:${S.ws_port}`);
      else if (a === "copy_link") await copy(S.uri);
      else if (a === "fg_copy") await copy(S.fg.args);
      else if (a === "fw_copy") await copy(ui.fw === "fg" ? S.fg.fw_cmd : S.firewall_cmd);
      else if (a === "fg_fw") { ui.fw = "fg"; render(); }
      else if (a === "fw") { ui.fw = "wifi"; render(); }
      else if (a === "fw_open") { const r = await api("firewall_open", {}); if (!r.ok) toast(r.msg || "—"); }
      else if (a === "settings") { ui.modal = true; render(); }
      else if (a === "close" || a === "scrim") { ui.modal = false; ui.fw = false; ui.rename = null; render(); }
      else if (a === "set") { await api("settings", { [el.dataset.k]: el.dataset.v }); await refresh(); }
      else if (a === "toggle") { await api("settings", { [el.dataset.k]: el.getAttribute("aria-checked") !== "true" }); await refresh(); }
      else if (a === "regen") { if (confirm(t("new_code_note"))) { await api("regen", {}); await refresh(); } }
      else if (a === "quit") { if (confirm(t("quit_note"))) { await api("quit", {}); } }
      else if (a === "kick") { await api("kick", { id: Number(el.dataset.id) }); }
      else if (a === "rumble") { await api("rumble_test", { id: Number(el.dataset.id) }); }
      else if (a === "rename") { ui.rename = { id: Number(el.dataset.id), name: el.dataset.name }; render(); }
      else if (a === "rename_cancel") { ui.rename = null; render(); }
      else if (a === "rename_save") { const v = $("#rename-input").value; const id = ui.rename.id; ui.rename = null; await api("rename", { id, name: v }); await refresh(); }
      else if (a === "usb_check") { const r = await api("usb_check", {}); toast(r.devices && r.devices.length ? t("usb_found") : t("usb_none")); await refresh(); }
      else if (a === "update") {
        const r = await api("update_check", {});
        if (!r.ok) toast(t("update_fail")); else if (r.newer) { toast(`${t("new_version")}: ${r.latest}`); if (r.url) window.open(r.url, "_blank"); } else toast(t("up_to_date"));
      }
      else if (a === "fg_toggle") { await api("fg_setup", { enabled: el.getAttribute("aria-checked") !== "true" }); await refresh(); }
      else if (a === "fg_ports") { await api("fg_setup", { http_port: $("#fg-http").value, telnet_port: $("#fg-tel").value }); await refresh(); }
      else if (a === "fg_phi") { window.open(`http://localhost:${S.fg.http_port}/`, "_blank"); }
      else if (["usb_setup", "install_adb", "install_driver", "recheck_driver"].includes(a)) { await api(a, {}); await refresh(); }
    } catch (err) { toast(String(err.message || err)); }
  });
  document.addEventListener("keydown", (e) => {
    if (ui.rename && e.key === "Enter") { const b = $('[data-act="rename_save"]'); if (b) b.click(); }
    if (e.key === "Escape" && (ui.modal || ui.fw || ui.rename)) { ui.modal = false; ui.fw = false; ui.rename = null; if (S) render(); }
  });
  document.addEventListener("change", async (e) => {
    if (e.target.matches('select[data-act="fg_preset"]')) { await api("fg_setup", { preset: e.target.value }); await refresh(); return; }
    if (e.target.matches('select[data-act="ip"]')) { await api("select_ip", { ip: e.target.value }); await refresh(); }
  });

  // ---------------------------------------------------------------- poll loop
  async function tick() {
    let delay = 1000;
    try {
      S = await api("state");
      ui.fails = 0;
      const sig = signature();
      if (sig !== ui.sig) { ui.sig = sig; render(); }
      updateLive();
      delay = S.clients.length ? 250 : 1000;
    } catch (err) {
      if (++ui.fails >= 4) {
        document.body.innerHTML = `<div class="empty" style="min-height:100%">${ic("unplug")}<strong>${t("closed")}</strong></div>`;
        return;
      }
    }
    setTimeout(tick, delay);
  }
  tick();
})();
