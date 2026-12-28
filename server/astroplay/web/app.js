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
      no_devices: "لا توجد أجهزة متصلة بعد", no_devices_hint: "عند اتصال الهاتف سيظهر هنا مع زمن الاستجابة وحالة الأزرار مباشرة.",
      pad: "الذراع", disconnect: "فصل الجهاز", copy_link: "نسخ رابط الاقتران", copied: "تم النسخ", adapter: "بطاقة الشبكة",
      fw_hint: "إن لم يتصل الهاتف، اسمح للبرنامج في جدار حماية ويندوز (الشبكات الخاصة).",
      language: "اللغة", theme: "المظهر", light: "فاتح", dark: "داكن", system: "تلقائي",
      autostart: "التشغيل مع ويندوز (في الخلفية)", usb_auto: "تفعيل نفق USB تلقائياً عند توصيل الهاتف",
      new_code: "كود اقتران جديد", new_code_note: "سيحتاج كل هاتف إلى مسح الكود من جديد. متابعة؟",
      quit: "إغلاق البرنامج", quit_note: "سيتم فصل جميع الأجهزة. متابعة؟", close: "إغلاق", log: "سجل النشاط",
      driver_missing: "تعريف ViGEmBus غير مثبت", driver_body: "هذا التعريف يجعل ويندوز يرى هاتفك كذراع Xbox 360 حقيقية. يحتاج التثبيت موافقة المسؤول مرة واحدة.",
      install_driver: "تثبيت التعريف", recheck: "إعادة الفحص", driver_started: "بدأ التثبيت… عند انتهائه اضغط «إعادة الفحص».",
      adb_missing: "أداة ADB غير موجودة", install_adb: "تنزيل ADB (حوالي 7 ميغابايت)", adb_running: "جارٍ التنزيل…",
      phone_found: "تم اكتشاف الهاتف", no_phone: "لم يُكتشف هاتف", unauthorized: "اقبل نافذة «السماح بتصحيح USB» على الهاتف",
      tunnel_on: "نفق USB يعمل", tunnel_off: "نفق USB غير مفعّل", setup_usb: "تفعيل الآن",
      closed: "تم إغلاق البرنامج. يمكنك إغلاق هذه النافذة.",
      fg_sub: "ريموت مخصص لمحاكي الطيران", fg_on: "متصل بـ FlightGear", fg_wait: "بانتظار تشغيل FlightGear…", fg_off: "الربط متوقف",
      fg_how: "شغّل FlightGear بهذه الخيارات (من المشغّل: Settings ← Additional Settings):", fg_preset: "نوع الطائرة", fg_enable: "تفعيل الربط",
      fg_note: "FlightGear مشروع مفتوح المصدر مستقل، وشعاره لأصحابه. لا توجد أي تبعية أو رعاية.",
    },
    en: {
      connect: "Connect", devices: "Connected devices", version: "Version", settings: "Settings",
      scan_wifi: "Open AstroPlay on your phone, choose Wi-Fi and scan the code. Phone and PC must be on the same network.",
      scan_usb: "Plug the phone in with a USB cable, then open AstroPlay, choose USB and scan the code (first time only).",
      usb_steps: ["Enable Developer options, then USB debugging on the phone.", "Plug in the cable and accept the debugging prompt.", "The tunnel is enabled automatically (or press “Enable now”).", "In the app: choose USB, then tap Connect."],
      no_devices: "No devices connected yet", no_devices_hint: "When a phone connects it shows up here with its latency and live button state.",
      pad: "Pad", disconnect: "Disconnect device", copy_link: "Copy pairing link", copied: "Copied", adapter: "Network adapter",
      fw_hint: "If the phone can't connect, allow the app in Windows Firewall (private networks).",
      language: "Language", theme: "Theme", light: "Light", dark: "Dark", system: "System",
      autostart: "Start with Windows (in background)", usb_auto: "Enable the USB tunnel automatically when a phone is plugged in",
      new_code: "New pairing code", new_code_note: "Every phone will need to scan the code again. Continue?",
      quit: "Quit AstroPlay", quit_note: "All devices will be disconnected. Continue?", close: "Close", log: "Activity log",
      driver_missing: "ViGEmBus driver is not installed", driver_body: "This driver lets Windows see your phone as a real Xbox 360 controller. Installing needs administrator approval once.",
      install_driver: "Install driver", recheck: "Check again", driver_started: "Installing… when it finishes press “Check again”.",
      adb_missing: "ADB not found", install_adb: "Download ADB (about 7 MB)", adb_running: "Downloading…",
      phone_found: "Phone detected", no_phone: "No phone detected", unauthorized: "Accept the “Allow USB debugging” prompt on the phone",
      tunnel_on: "USB tunnel active", tunnel_off: "USB tunnel off", setup_usb: "Enable now",
      closed: "AstroPlay has exited. You can close this window.",
      fg_sub: "Custom remotes for the flight simulator", fg_on: "Connected to FlightGear", fg_wait: "Waiting for FlightGear to start…", fg_off: "Bridge disabled",
      fg_how: "Start FlightGear with these options (launcher: Settings > Additional Settings):", fg_preset: "Aircraft type", fg_enable: "Enable bridge",
      fg_note: "FlightGear is an independent open-source project; its logo belongs to its authors. No affiliation or endorsement.",
    },
  };

  const B = { DU: 1, DD: 2, DL: 4, DR: 8, START: 16, BACK: 32, L3: 64, R3: 128, LB: 256, RB: 512, GUIDE: 1024, A: 4096, B: 8192, X: 16384, Y: 32768 };

  let S = null;                       // last state from the server
  const ui = { mode: "wifi", modal: false, sig: "", fails: 0 };

  const $ = (s, r = document) => r.querySelector(s);
  const lang = () => (S ? S.settings.lang : "ar");
  const t = (k) => (T[lang()] && T[lang()][k]) ?? T.en[k] ?? k;
  const nf = (n) => (lang() === "ar" ? Number(n).toLocaleString("ar-EG", { useGrouping: false }) : String(n));
  const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  const ic = (n) => `<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${(window.ICONS || {})[n] || ""}</svg>`;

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
    toastTimer = setTimeout(() => el.classList.remove("show"), 1800);
  }

  // ---------------------------------------------------------------- views
  function chip(kind, text, icon) {
    return `<span class="chip ${kind}">${icon ? ic(icon) : '<span class="dot"></span>'}<span>${text}</span></span>`;
  }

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
    h += `</div>`;
    if (!u.adb) {
      h += `<div class="row"><button class="btn" data-act="install_adb" ${task === "running" ? "disabled" : ""}>${ic("download")}${task === "running" ? t("adb_running") : t("install_adb")}</button></div>`;
      if (task.startsWith("error")) h += `<p class="tech-num muted">${esc(task)}</p>`;
    } else if (u.devices.length && !u.reversed) {
      h += `<div class="row"><button class="btn" data-act="usb_setup">${ic("usb")}${t("setup_usb")}</button></div>`;
    }
    h += `<ol class="steps">${t("usb_steps").map((s) => `<li>${s}</li>`).join("")}</ol></div>`;
    return h;
  }

  function connectCard() {
    const q = S.qr;
    const qr = `<svg viewBox="0 0 ${q.size} ${q.size}" shape-rendering="crispEdges" role="img" aria-label="QR"><path d="${q.d}"/></svg>`;
    const adapters = S.ips.length > 1
      ? `<select data-act="ip" aria-label="${t("adapter")}">${S.ips.map((i) => `<option value="${esc(i.ip)}" ${i.ip === S.ip ? "selected" : ""}>${esc(i.ip)} — ${esc(i.name)}</option>`).join("")}</select>`
      : `<span class="tech-num">${esc(S.ip)}</span>`;
    return `<section class="card"><h2>${t("connect")}</h2>
      <div class="seg" role="group">
        <button data-act="mode" data-v="wifi" aria-pressed="${ui.mode === "wifi"}">${ic("wifi")}<span class="brand-en">Wi-Fi</span></button>
        <button data-act="mode" data-v="usb" aria-pressed="${ui.mode === "usb"}">${ic("usb")}<span class="brand-en">USB</span></button>
      </div>
      <p class="muted" style="margin-top:12px">${t(ui.mode === "wifi" ? "scan_wifi" : "scan_usb")}</p>
      ${ui.mode === "usb" ? usbPanel() : ""}
      <div class="qr">${qr}</div>
      <div class="addr">${adapters}<span class="tech-num">:${S.ws_port}</span>
        <button class="icon-btn" data-act="copy" title="${t("copy_link")}" aria-label="${t("copy_link")}">${ic("copy")}</button></div>
      ${ui.mode === "wifi" ? `<p class="muted" style="margin-top:8px;font-size:.9em">${t("fw_hint")}</p>` : ""}
    </section>`;
  }

  function infoCard() {
    return `<section class="card slim">${ic("info")}<span class="muted">${t("version")}</span>
      <span class="tech-num">${esc(S.version)}</span><span class="grow"></span>
      <button class="icon-btn" data-act="settings" title="${t("settings")}" aria-label="${t("settings")}">${ic("settings")}</button></section>`;
  }

  function padSvg(id) {
    const c = (k, x, y, r, label) => `<g><circle class="p" id="${id}-${k}" cx="${x}" cy="${y}" r="${r}"/>${label ? `<text x="${x}" y="${y}">${label}</text>` : ""}</g>`;
    const r = (k, x, y, w, h, label) => `<g><rect class="p" id="${id}-${k}" x="${x}" y="${y}" width="${w}" height="${h}" rx="${h / 2}"/>${label ? `<text x="${x + w / 2}" y="${y + h / 2}">${label}</text>` : ""}</g>`;
    return `<svg class="live" viewBox="0 0 300 120" dir="ltr" aria-hidden="true">
      ${r("LB", 20, 4, 56, 14, "LB")}${r("RB", 224, 4, 56, 14, "RB")}
      <rect class="p" x="20" y="24" width="56" height="6" rx="3"/><rect class="stick" id="${id}-lt" x="20" y="24" width="0" height="6" rx="3"/>
      <rect class="p" x="224" y="24" width="56" height="6" rx="3"/><rect class="stick" id="${id}-rt" x="224" y="24" width="0" height="6" rx="3"/>
      ${c("L3", 82, 72, 22)}<circle class="stick" id="${id}-ls" cx="82" cy="72" r="9"/>
      ${c("R3", 190, 92, 22)}<circle class="stick" id="${id}-rs" cx="190" cy="92" r="9"/>
      ${c("DU", 40, 78, 7)}${c("DD", 40, 106, 7)}${c("DL", 26, 92, 7)}${c("DR", 54, 92, 7)}
      ${c("Y", 254, 64, 10, "Y")}${c("A", 254, 94, 10, "A")}${c("X", 238, 79, 10, "X")}${c("B", 270, 79, 10, "B")}
      ${c("BACK", 124, 50, 7)}${c("GUIDE", 150, 50, 8)}${c("START", 176, 50, 7)}</svg>`;
  }

  function devHtml(c) {
    const usb = c.mode === "usb";
    return `<div class="dev" data-id="${c.id}">
      <div class="dev-head">${ic("smartphone")}
        <div class="grow"><div class="dev-name">${esc(c.name)}</div><div class="muted tech-num">${esc(c.ip)}</div></div>
        <button class="icon-btn" data-act="kick" data-id="${c.id}" title="${t("disconnect")}" aria-label="${t("disconnect")}">${ic("unplug")}</button></div>
      <div class="dev-meta">${chip("ok", `${t("pad")} ${nf(c.pad)}`)}
        <span class="chip">${ic(usb ? "usb" : "wifi")}<span class="brand-en">${usb ? "USB" : "Wi-Fi"}</span></span>
        <span class="chip tech-num" id="d${c.id}-tr"></span><span class="chip tech-num" id="d${c.id}-rtt"></span><span class="chip tech-num" id="d${c.id}-pps"></span></div>
      ${padSvg("d" + c.id)}</div>`;
  }

  function fgCard() {
    const f = S.fg;
    if (!f) return "";
    const on = f.enabled && f.connected;
    return `<section class="card"><div class="fg-head"><img src="flightgear.svg" alt="FlightGear" width="44" height="44">
        <div class="grow"><h2 style="margin:0">FlightGear</h2><div class="muted">${t("fg_sub")}</div></div>
        ${chip(on ? "ok" : "warn", on ? t("fg_on") : f.enabled ? t("fg_wait") : t("fg_off"))}</div>
      <div class="field"><span>${t("fg_enable")}</span><button class="switch" role="switch" data-act="fg_toggle" aria-checked="${f.enabled}"></button></div>
      <div class="field"><span>${t("fg_preset")}</span><select data-act="fg_preset">${Object.entries(f.presets).map(([k, n]) => `<option value="${esc(k)}" ${k === f.preset ? "selected" : ""}>${esc(n)}</option>`).join("")}</select></div>
      <p class="muted" style="margin-top:8px">${t("fg_how")}</p>
      <div class="addr" style="margin-top:6px"><code class="tech-num">${esc(f.args)}</code>
        <button class="icon-btn" data-act="fg_copy" title="${t("copy_link")}" aria-label="${t("copy_link")}">${ic("copy")}</button></div>
      <p class="muted" style="margin-top:8px;font-size:.8em">${t("fg_note")}</p></section>`;
  }

  function devicesCard() {
    const body = S.clients.length
      ? S.clients.map(devHtml).join("")
      : `<div class="empty">${ic("smartphone")}<strong>${t("no_devices")}</strong><span>${t("no_devices_hint")}</span></div>`;
    return `<section class="card"><h2>${t("devices")}</h2>${body}</section>`;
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
      <div class="field"><span>${t("theme")}</span>${seg("theme", [["light", t("light"), "sun"], ["dark", t("dark"), "moon"], ["system", t("system"), "monitor"]], L.theme)}</div>
      <div class="field"><span>${t("autostart")}</span>${sw("autostart", L.autostart)}</div>
      <div class="field"><span>${t("usb_auto")}</span>${sw("usb_auto", L.usb_auto)}</div>
      <div class="field"><span>${t("new_code")}</span><button class="btn ghost small" data-act="regen">${ic("rotate-ccw")}</button></div>
      <h2 style="margin-top:16px;font-size:1.05em">${t("log")}</h2>
      <pre class="log">${esc(S.log.join("\n"))}</pre>
      <div class="row" style="margin-top:16px;justify-content:space-between">
        <button class="btn ghost" data-act="quit">${t("quit")}</button>
        <button class="btn" data-act="close">${t("close")}</button></div></div></div>`;
  }

  // ---------------------------------------------------------------- render
  function applyTheme() {
    const L = S.settings;
    const el = document.documentElement;
    el.lang = L.lang;
    el.dir = L.lang === "ar" ? "rtl" : "ltr";
    el.dataset.theme = L.theme === "system" ? (matchMedia("(prefers-color-scheme: dark)").matches ? "dark" : "light") : L.theme;
  }

  function signature() {
    return JSON.stringify([S.settings, S.ips, S.ip, S.uri, S.driver, S.usb, S.task, S.fg && [S.fg.enabled, S.fg.connected, S.fg.preset], S.clients.map((c) => [c.id, c.name, c.mode, c.pad]),
      ui.mode, ui.modal, ui.modal ? S.log : 0]);
  }

  function render() {
    applyTheme();
    $("#app").innerHTML = `<div class="shell"><div class="col">${driverBanner()}${connectCard()}${infoCard()}</div>
      <div class="col">${devicesCard()}${fgCard()}</div></div>${ui.modal ? settingsModal() : ""}`;
  }

  function updateLive() {
    for (const c of S.clients) {
      const id = "d" + c.id;
      const set = (k, on) => { const e = document.getElementById(`${id}-${k}`); if (e) e.classList.toggle("on", !!on); };
      const txt = (k, v) => { const e = document.getElementById(`${id}-${k}`); if (e && e.textContent !== v) e.textContent = v; };
      txt("tr", c.transport === "udp" ? "UDP" : "WS");
      txt("rtt", c.rtt == null ? "– ms" : `${c.rtt} ms`);
      txt("pps", `${c.pps} Hz`);
      const i = c.input || { b: 0, lt: 0, rt: 0, lx: 0, ly: 0, rx: 0, ry: 0 };
      for (const k of Object.keys(B)) set(k, i.b & B[k]);
      const w = (k, v) => { const e = document.getElementById(`${id}-${k}`); if (e) e.setAttribute("width", String((v / 255) * 56)); };
      w("lt", i.lt); w("rt", i.rt);
      const mv = (k, cx, cy, x, y) => { const e = document.getElementById(`${id}-${k}`); if (e) { e.setAttribute("cx", String(cx + (x / 32768) * 13)); e.setAttribute("cy", String(cy - (y / 32768) * 13)); } };
      mv("ls", 82, 72, i.lx, i.ly); mv("rs", 190, 92, i.rx, i.ry);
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
      else if (a === "fg_copy") { await navigator.clipboard.writeText(S.fg.args); toast(t("copied")); }
      else if (a === "fg_toggle") { await api("fg_setup", { enabled: el.getAttribute("aria-checked") !== "true" }); await refresh(); }
      else if (a === "copy") { await navigator.clipboard.writeText(S.uri); toast(t("copied")); }
      else if (a === "settings") { ui.modal = true; render(); }
      else if (a === "close" || a === "scrim") { ui.modal = false; render(); }
      else if (a === "set") { await api("settings", { [el.dataset.k]: el.dataset.v }); await refresh(); }
      else if (a === "toggle") { await api("settings", { [el.dataset.k]: el.getAttribute("aria-checked") !== "true" }); await refresh(); }
      else if (a === "regen") { if (confirm(t("new_code_note"))) { await api("regen", {}); await refresh(); } }
      else if (a === "quit") { if (confirm(t("quit_note"))) { await api("quit", {}); } }
      else if (a === "kick") { await api("kick", { id: Number(el.dataset.id) }); }
      else if (["usb_setup", "install_adb", "install_driver", "recheck_driver"].includes(a)) { await api(a, {}); await refresh(); }
    } catch (err) { toast(String(err.message || err)); }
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
