const $ = (s) => document.querySelector(s);
const view = $("#view"), tabs = $("#tabs");
const ART = ["🛋️","☕","🎮","📚","🌧️","🍜","🧦","🎬","🕯️","🫖","🌙","🍿"];
let me = null, pollTimer = null;

// API base: empty = same-origin (web build); in the APK, config.js points
// the bundled UI at the deployed backend and the session rides a Bearer
// token instead of a cookie (cross-origin cookies are unreliable).
const API_BASE = (window.HB_API || "").replace(/\/+$/, "");
const TOKEN_KEY = "hb_token";

async function api(path, opts = {}) {
  const headers = { "Content-Type": "application/json", ...(opts.headers || {}) };
  if (API_BASE) {
    const t = localStorage.getItem(TOKEN_KEY);
    if (t) headers.Authorization = "Bearer " + t;
  }
  let r;
  try { r = await fetch(API_BASE + path, { ...opts, headers }); }
  catch { throw new Error("Can't reach Homebodies — check your connection."); }
  let data = null;
  try { data = await r.json(); } catch {}
  if (r.status === 401) localStorage.removeItem(TOKEN_KEY);
  if (!r.ok) throw new Error((data && data.detail) || "Something went wrong");
  if (API_BASE && data && data.session) localStorage.setItem(TOKEN_KEY, data.session);
  return data;
}
const esc = (s) => String(s ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
function when(ts) {
  const d = (Date.now() / 1000 - ts) / 60;
  if (d < 1) return "just now";
  if (d < 60) return Math.floor(d) + "m ago";
  if (d < 1440) return Math.floor(d / 60) + "h ago";
  return Math.floor(d / 1440) + "d ago";
}
function tile(id, cls = "avatar") {
  const h = (id * 47) % 360;
  return `<span class="${cls}" style="background:linear-gradient(160deg,hsl(${h},50%,74%),hsl(${(h + 50) % 360},55%,52%))">${ART[id % ART.length]}</span>`;
}
function toast(html, ms = 4200) {
  const t = $("#toast");
  t.innerHTML = html; t.hidden = false;
  clearTimeout(t._h); t._h = setTimeout(() => (t.hidden = true), ms);
  return t;
}
function setTheme(mode) {
  localStorage.setItem("hb_theme", mode);
  const dark = mode === "dark" || (mode === "system" && matchMedia("(prefers-color-scheme: dark)").matches);
  document.documentElement.dataset.theme = dark ? "dark" : "light";
}
$("#theme-btn").onclick = () => {
  const cur = localStorage.getItem("hb_theme") || "system";
  setTheme(cur === "system" ? "light" : cur === "light" ? "dark" : "system");
};

function nav(name) {
  tabs.hidden = !me;
  document.querySelectorAll("[data-tab]").forEach((a) => a.classList.toggle("on", a.dataset.tab === name));
}
function go(hash) { if (location.hash !== hash) location.hash = hash; }

async function requireMe() {
  try { me = await api("/me"); } catch { me = null; }
}

/* ---------- auth ---------- */
function viewAuth(err = "") {
  nav("");
  view.innerHTML = `
    <div class="hero"><span class="big">🏡</span><h1>Homebodies</h1>
      <p class="tagline">Stay in. Stay near.</p>
      <p class="sub">For people who would rather be cozy at home — with good company a short walk away.</p></div>
    <div class="card">
      <div class="chips" id="mode">
        <button class="chip on" data-m="login">Sign in</button>
        <button class="chip" data-m="register">Create account</button>
      </div>
      <form id="f">
        <div id="reg-only" hidden>
          <label>Display name</label><input name="display_name" type="text" required maxlength="32">
          <label>Username</label><input name="username" type="text" required pattern="[a-zA-Z0-9_.]{2,32}">
          <label>I am</label><select name="gender"><option value="woman">a woman</option><option value="man">a man</option><option value="nonbinary">non-binary</option></select>
          <label>Age</label><input name="age" type="number" min="18" max="99" required value="25">
        </div>
        <label>Email</label><input name="email" type="email" required autocomplete="email">
        <label>Password</label><input name="password" type="password" required minlength="8" autocomplete="current-password">
        <div class="err">${esc(err)}</div>
        <button class="btn" type="submit">Home is where the heart is</button>
      </form>
    </div>
    <p class="sub" style="text-align:center;font-size:12px">By joining you agree to our
      <a href="/legal-terms.html">Terms</a> &amp;
      <a href="/legal-privacy.html">Privacy policy</a>.</p>`;
  let mode = "login";
  const setMode = (m) => {
    mode = m;
    document.querySelectorAll("#mode .chip").forEach((c) => c.classList.toggle("on", c.dataset.m === m));
    const reg = $("#reg-only");
    reg.hidden = m === "login";
    // disabled fields skip HTML5 validation and FormData — hidden `required`
    // inputs would otherwise block submit invisibly
    reg.querySelectorAll("input,select").forEach((el) => (el.disabled = m === "login"));
  };
  setMode("login");
  $("#mode").onclick = (e) => { const b = e.target.closest(".chip"); if (b) setMode(b.dataset.m); };
  $("#f").onsubmit = async (e) => {
    e.preventDefault();
    const fd = Object.fromEntries(new FormData(e.target).entries());
    try {
      if (mode === "register") { fd.age = parseInt(fd.age, 10); await api("/register", { method: "POST", body: JSON.stringify(fd) }); }
      else await api("/login", { method: "POST", body: JSON.stringify({ email: fd.email, password: fd.password }) });
      await requireMe();
      go(Object.keys(me.settings).length ? "#/deck" : "#/onboarding");
    } catch (err2) { $(".err").textContent = err2.message; }
  };
}

/* ---------- onboarding + settings form (shared) ---------- */
function settingsForm(s, submitLabel, ondone) {
  const intents = [["casual", "Keeping it light"], ["relationship", "Something real"], ["friendship", "Cozy friends"]];
  return `
    <form id="prefs">
      <h2>What brings you in?</h2>
      <div class="chips" id="intent">
        ${intents.map(([v, l]) => `<button type="button" class="chip ${s.intent === v ? "on" : ""}" data-v="${v}">${l}</button>`).join("")}
      </div>
      <h2>Show me</h2>
      <div class="chips" id="who">
        ${[["everyone", "Everyone"], ["women", "Women"], ["men", "Men"]].map(([v, l]) => `<button type="button" class="chip ${(s.show_gender || "everyone") === v ? "on" : ""}" data-v="${v}">${l}</button>`).join("")}
      </div>
      <h2>Age range</h2>
      <label>Minimum: <output>${s.age_min ?? 18}</output></label>
      <input id="amin" type="range" min="18" max="99" value="${s.age_min ?? 18}">
      <label>Maximum: <output>${s.age_max ?? 99}</output></label>
      <input id="amax" type="range" min="18" max="99" value="${s.age_max ?? 99}">
      <h2>Within</h2>
      <label><output>${s.radius_km ?? 50}</output> km of home</label>
      <input id="rad" type="range" min="1" max="100" value="${s.radius_km ?? 50}">
      <button class="btn" type="submit">${submitLabel}</button>
    </form>`;
}
function wireSettings(ondone) {
  let intent = (me.settings || {}).intent || "";
  let who = (me.settings || {}).show_gender || "everyone";
  $("#intent").onclick = (e) => { const b = e.target.closest(".chip"); if (!b) return; intent = b.dataset.v; document.querySelectorAll("#intent .chip").forEach((c) => c.classList.toggle("on", c === b)); };
  $("#who").onclick = (e) => { const b = e.target.closest(".chip"); if (!b) return; who = b.dataset.v; document.querySelectorAll("#who .chip").forEach((c) => c.classList.toggle("on", c === b)); };
  const bindOut = (id) => { const el = $(id); el.oninput = () => { el.previousElementSibling.querySelector("output").textContent = el.value; }; };
  ["#amin", "#amax", "#rad"].forEach(bindOut);
  $("#prefs").onsubmit = async (e) => {
    e.preventDefault();
    const s = { ...me.settings, intent, show_gender: who,
      age_min: parseInt($("#amin").value, 10), age_max: parseInt($("#amax").value, 10),
      radius_km: parseInt($("#rad").value, 10) };
    if (s.age_min > s.age_max) { toast("Minimum age is above the maximum — swap those."); return; }
    me.settings = await api("/settings", { method: "PUT", body: JSON.stringify({ settings: s }) });
    ondone();
  };
}
function viewOnboarding() {
  nav("");
  view.innerHTML = `<h1>Settle in</h1><p class="sub">Tell us what cozy looks like for you.</p>
    <div class="card">${settingsForm(me.settings || {}, "Save & start browsing", () => go("#/deck"))}</div>`;
  wireSettings(() => go("#/deck"));
}

/* ---------- deck ---------- */
async function viewDeck() {
  nav("deck");
  view.innerHTML = `<h1>Cozy company</h1><p class="sub">Nearby homebodies, refreshed like a good throw blanket.</p><div id="deckwrap"><div class="empty"><span class="big">🫖</span>Putting the kettle on…</div></div>`;
  let cards;
  try { cards = (await api("/deck")).cards; }
  catch (e) { view.querySelector("#deckwrap").innerHTML = `<div class="empty">${esc(e.message)}</div>`; return; }
  const wrap = view.querySelector("#deckwrap");
  if (!cards.length) {
    wrap.innerHTML = `<div class="empty"><span class="big">🛋️</span>Nothing cozy in range yet.
      <p>Widen your radius in <a class="link" href="#/account">Account</a> or check back after work.</p></div>`;
    return;
  }
  wrap.innerHTML = `<div class="deck">${cards.slice(0, 3).reverse().map((c, i, arr) => `
    <div class="deck-card" data-i="${arr.length - 1 - i}" style="z-index:${i + 1};background:linear-gradient(160deg,hsl(${(c.id * 47) % 360},50%,72%),hsl(${((c.id * 47) + 50) % 360},55%,50%))">
      <span class="art">${ART[c.id % ART.length]}</span>
      <div class="info"><div class="name">${esc(c.display_name)}, ${c.age}</div>
        <div class="meta">@${esc(c.username)} · ${c.distance_km} km away · ${esc(c.gender)}</div>
        ${c.bio ? `<div class="bio">${esc(c.bio)}</div>` : ""}</div>
    </div>`).join("")}</div>
    <div class="swipes">
      <button class="swipe no" id="pass" title="Pass">✕</button>
      <button class="swipe yes" id="yes" title="Snuggle">♥</button>
    </div>`;
  let idx = 0;
  const act = async (value) => {
    const card = wrap.querySelector(`.deck-card[data-i="${idx}"]`);
    if (!card) return;
    card.classList.add(value ? "gone-right" : "gone-left");
    const c = cards[idx++];
    try {
      const r = await api("/like", { method: "POST", body: JSON.stringify({ target_id: c.id, value }) });
      if (r.matched) {
        toast(`🎉 It's a match with ${esc(c.display_name)}! She has 24 hours to make the first move.`, 6000)
          .onclick = () => go("#/matches");
      }
    } catch (e) { toast(esc(e.message)); }
    const next = wrap.querySelector(`.deck-card[data-i="${idx}"]`);
    if (next) next.style.zIndex = 10;
    if (idx >= cards.length) setTimeout(() => {
      wrap.innerHTML = `<div class="empty"><span class="big">🛋️</span>That's everyone nearby for now.</div>`;
      $(".swipes").hidden = true;
    }, 400);
  };
  $("#pass").onclick = () => act(0);
  $("#yes").onclick = () => act(1);
}

/* ---------- matches ---------- */
async function viewMatches() {
  nav("matches");
  view.innerHTML = `<h1>Matches</h1><p class="sub">In Homebodies, she makes the first move.</p><div id="mlist">…</div>`;
  let list;
  try { list = (await api("/matches")).matches; }
  catch (e) { view.querySelector("#mlist").innerHTML = esc(e.message); return; }
  const box = view.querySelector("#mlist");
  if (!list.length) {
    box.innerHTML = `<div class="empty"><span class="big">💌</span>No matches yet.<br>The right homebody is out there.</div>`;
    return;
  }
  box.innerHTML = list.map((m) => {
    let status;
    if (m.last_message) status = `${m.last_message.mine ? "You: " : ""}${esc(m.last_message.body.slice(0, 48))}`;
    else if (m.expired) status = "The 24-hour window closed.";
    else if (m.can_message) status = `You have ${m.hours_left}h to say something cozy`;
    else status = `She has ${m.hours_left}h to make the first move`;
    const hot = !m.last_message && !m.expired;
    return `<div class="match-row"><a href="#/chat/${m.conversation_id}">
      ${tile(m.user.id)}<div><div class="who">${esc(m.user.display_name)}, ${m.user.age}</div>
      <div class="status ${hot ? "hot" : ""}">${status}</div></div></a>
      ${m.expired ? `<button class="chip" data-rematch="${m.user.id}">Rematch</button>`
        : hot ? `<span class="badge">new</span>` : (m.last_message ? `<span class="status">${when(m.last_message.created_at)}</span>` : "")}</div>`;
  }).join("");
  box.querySelectorAll("[data-rematch]").forEach((b) => b.onclick = async () => {
    await api("/rematch", { method: "POST", body: JSON.stringify({ target_id: parseInt(b.dataset.rematch, 10) }) });
    viewDeck();
  });
}

/* ---------- chat ---------- */
async function viewChat(cid) {
  nav("matches");
  view.innerHTML = `<div id="chatbody">…</div>`;
  const render = async () => {
    let d;
    try { d = await api(`/matches/${cid}/messages`); }
    catch (e) { $("#chatbody").innerHTML = esc(e.message); return; }
    const bubbles = d.messages.map((m) => `<div class="bubble ${m.mine ? "me" : "them"}">${esc(m.body)}</div>`).join("")
      || `<div class="when">${d.can_message ? "Say the first cozy thing." : "Waiting on her to start."}</div>`;
    const first = d.messages.length ? d.messages[0].created_at : Date.now() / 1000;
    $("#chatbody").innerHTML = `
      <div class="chat-head"><a class="back" href="#/matches">←</a>${tile(d.peer.id)}
        <div><strong>${esc(d.peer.display_name)}</strong><div class="status">${d.peer.distance_km} km away</div></div></div>
      <div class="thread" id="thread"><div class="when">${when(first)}</div>${bubbles}</div>
      ${d.can_message ? `<div class="composer"><input id="msg" type="text" placeholder="Say something cozy…" autocomplete="off"><button class="btn" id="send">Send</button></div>`
        : `<div class="locked">🕯️ In Homebodies, she makes the first move.<br>Hang tight — ${esc(d.peer.display_name)} has 24 hours.</div>`}`;
    const thread = $("#thread"); if (thread) thread.scrollTop = thread.scrollHeight;
    const input = $("#msg");
    if (input) {
      input.focus();
      const send = async () => {
        const body = input.value.trim(); if (!body) return;
        input.value = "";
        try { await api(`/matches/${cid}/messages`, { method: "POST", body: JSON.stringify({ body }) }); render(); }
        catch (e) { toast(esc(e.message)); input.value = body; }
      };
      $("#send").onclick = send;
      input.onkeydown = (e) => { if (e.key === "Enter") send(); };
    }
  };
  await render();
  clearInterval(pollTimer);
  pollTimer = setInterval(() => { if (location.hash.startsWith("#/chat/")) render(); else clearInterval(pollTimer); }, 5000);
}

/* ---------- account ---------- */
async function viewAccount() {
  nav("account");
  const s = me.settings || {};
  view.innerHTML = `
    <div class="card" style="display:flex;gap:14px;align-items:center">
      ${tile(me.id)}<div><h1 style="margin:0">${esc(me.display_name)}, ${me.age}</h1>
      <div class="sub" style="margin:0">@${esc(me.username)} · ${esc(me.gender)}</div></div>
    </div>
    <div class="card"><h2 style="margin-top:0">About me</h2>
      <textarea id="bio" rows="3" maxlength="200" placeholder="Movie nights, sourdough, long baths…">${esc(me.bio || "")}</textarea>
      <button class="btn ghost" id="savebio">Save bio</button></div>
    <div class="card">${settingsForm(s, "Save preferences", null)}</div>
    <div class="card"><h2 style="margin-top:0">Look & feel</h2>
      <div class="chips" id="theme">
        ${["system", "light", "dark"].map((v) => `<button type="button" class="chip ${(localStorage.getItem("hb_theme") || "system") === v ? "on" : ""}" data-v="${v}">${v}</button>`).join("")}
      </div></div>
    <div class="card"><button class="btn ghost" id="del" style="color:#c44">Delete account</button></div>
    <div class="card"><button class="btn ghost" id="out">Sign out</button></div>`;
  wireSettings(() => toast("Preferences saved."));
  $("#savebio").onclick = async () => {
    const bio = $("#bio").value;
    me = { ...me, ...(await api("/profile", { method: "PUT", body: JSON.stringify({ bio }) })) };
    toast("Saved.");
  };
  $("#theme").onclick = (e) => {
    const b = e.target.closest(".chip"); if (!b) return;
    setTheme(b.dataset.v);
    document.querySelectorAll("#theme .chip").forEach((c) => c.classList.toggle("on", c === b));
  };
  $("#out").onclick = async () => { await api("/logout", { method: "POST" }); localStorage.removeItem(TOKEN_KEY); me = null; go("#/auth"); };
  $("#del").onclick = async () => {
    if (!confirm("Delete your account and everything in it? This cannot be undone.")) return;
    await api("/account", { method: "DELETE" });
    localStorage.removeItem(TOKEN_KEY);
    me = null;
    go("#/auth");
    toast("Your account and data are gone. Take care of yourself.");
  };
  const f = $("#prefs");
  if (f) f.onsubmit = async (e) => {
    e.preventDefault();
    const s2 = { ...me.settings, intent: (me.settings || {}).intent, show_gender: (me.settings || {}).show_gender || "everyone",
      age_min: parseInt($("#amin").value, 10), age_max: parseInt($("#amax").value, 10), radius_km: parseInt($("#rad").value, 10) };
    if (s2.age_min > s2.age_max) { toast("Minimum age is above the maximum — swap those."); return; }
    me.settings = await api("/settings", { method: "PUT", body: JSON.stringify({ settings: s2 }) });
    toast("Preferences saved.");
  };
}

/* ---------- router ---------- */
async function route() {
  clearInterval(pollTimer);
  const h = location.hash || "#/auth";
  if (!me) await requireMe();
  if (h === "#/auth") { if (me) return go("#/deck"); return viewAuth(); }
  if (!me) { if (h !== "#/auth") return viewAuth("Please sign in first."); }
  if (!me) return;
  if (!Object.keys(me.settings || {}).length && h !== "#/onboarding") return go("#/onboarding");
  if (h === "#/onboarding") return viewOnboarding();
  if (h === "#/deck") return viewDeck();
  if (h === "#/matches") return viewMatches();
  if (h.startsWith("#/chat/")) return viewChat(h.split("/")[2]);
  if (h === "#/account") return viewAccount();
  go(me ? "#/deck" : "#/auth");
}
window.addEventListener("hashchange", route);
route();
