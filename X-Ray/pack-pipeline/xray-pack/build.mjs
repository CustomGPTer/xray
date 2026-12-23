// X-Ray daily pack builder. Runs once a day on GitHub (see .github/workflows/xray-pack.yml).
//
// What it does, in order, within a time budget so it never runs away:
//   1. Kits: Exodus Privacy's public tracker list -> extra kit signatures (packer.jar sigs).
//   2. Catalogue: Google Play top charts (UK) + every F-Droid app.
//   3. Play details and "Data safety" answers for new apps, then a rolling refresh.
//   4. Exodus Privacy public report pages for apps with a new version (read slowly: they are a small non-profit).
//   5. Our own scans of the most popular apps: APK from APKPure -> packer.jar scan -> deleted.
//   6. Scores for everything with the same Kotlin code the phone uses (packer.jar score).
//   7. Icons and company logos, shrunk on the server.
//   8. Pack files named by their SHA-256, uploaded; index.json signed by the site; old files pruned.
//
// DRY=1 writes everything to ./out without uploading (for testing).

import gplayMod from "google-play-scraper";
import sharp from "sharp";
import { execFileSync } from "node:child_process";
import { createHash } from "node:crypto";
import { gzipSync, gunzipSync } from "node:zlib";
import fs from "node:fs";
import path from "node:path";

const gplay = gplayMod.default ?? gplayMod;
const SITE = "https://torusapps.com";
const DRY = !!process.env.DRY;
const T0 = Date.now();
const BUDGET = (Number(process.env.BUDGET_MIN) || 40) * 60_000;
const CAP = (k, d) => Number(process.env["CAP_" + k]) || d;
const PLAY_MAX = CAP("PLAY", 5000);
const OUT = path.resolve("out");
const WORK = path.resolve("work");
const TODAY = new Date().toISOString().slice(0, 10);
const JAR = path.resolve("packer.jar");
const APKANALYZER = process.env.APKANALYZER || `${process.env.ANDROID_HOME || "/usr/local/lib/android/sdk"}/cmdline-tools/latest/bin/apkanalyzer`;
const UA = "TorusApps-XRay/1.0 (+https://torusapps.com/xray/)";

fs.mkdirSync(OUT, { recursive: true });
fs.mkdirSync(WORK, { recursive: true });

const left = () => BUDGET - (Date.now() - T0);
const log = (...a) => console.log(`[${((Date.now() - T0) / 60000).toFixed(1)}m]`, ...a);
const sleep = ms => new Promise(r => setTimeout(r, ms));
const sha = b => createHash("sha256").update(b).digest("hex");
const daysAgo = d => (Date.now() - Date.parse(d || "2000-01-01")) / 86_400_000;

// ---------- talking to torusapps.com ----------
let tok = null, tokAt = 0;
async function oidc() {
  if (tok && Date.now() - tokAt < 4 * 60_000) return tok;
  const r = await fetch(`${process.env.ACTIONS_ID_TOKEN_REQUEST_URL}&audience=torusapps-xray-pack`, {
    headers: { Authorization: `bearer ${process.env.ACTIONS_ID_TOKEN_REQUEST_TOKEN}` },
  });
  tok = (await r.json()).value; tokAt = Date.now();
  return tok;
}
async function admin(method, query, body, type = "application/octet-stream") {
  for (let i = 0; i < 4; i++) {
    try {
      const r = await fetch(`${SITE}/admin/xray-pack?${query}`, {
        method, body, headers: { Authorization: `Bearer ${await oidc()}`, ...(body ? { "Content-Type": type } : {}) },
      });
      if (r.status < 500) return r;
    } catch (e) { log("admin retry", query, e.message); }
    await sleep(2000 * (i + 1));
  }
  throw new Error("torusapps.com didn't answer: " + query);
}

// ---------- state from last run ----------
async function loadState() {
  if (DRY) {
    const f = path.join(WORK, "state.json.gz");
    return fs.existsSync(f) ? JSON.parse(gunzipSync(fs.readFileSync(f))) : { apps: {}, logos: {} };
  }
  const r = await admin("GET", "key=state");
  if (r.status === 404) return { apps: {}, logos: {} };
  return JSON.parse(gunzipSync(Buffer.from(await r.arrayBuffer())));
}
async function saveState(s) {
  const gz = gzipSync(JSON.stringify(s));
  if (DRY) fs.writeFileSync(path.join(WORK, "state.json.gz"), gz);
  else await admin("PUT", "key=state", gz, "application/gzip");
}

async function get(url, opts = {}) {
  for (let i = 0; i < 3; i++) {
    try {
      const r = await fetch(url, { headers: { "User-Agent": UA, ...(opts.headers || {}) }, redirect: "follow", signal: AbortSignal.timeout(opts.timeout || 15000) });
      if (r.ok || r.status === 404) return r;
      if (r.status === 429 || r.status === 503) await sleep(31000); // asked to slow down
    } catch (e) { /* retry */ }
    await sleep(1500 * (i + 1));
  }
  return null;
}

// ---------- 1. kits ----------
async function kits(state) {
  const r = await get("https://reports.exodus-privacy.eu.org/api/trackers");
  const raw = path.join(WORK, "exodus_trackers.json");
  if (r && r.ok) { const t = await r.text(); fs.writeFileSync(raw, t); state.trackers = t; }
  else if (state.trackers) { log("Exodus list unavailable, using yesterday's"); fs.writeFileSync(raw, state.trackers); }
  if (!fs.existsSync(raw)) throw new Error("No Exodus tracker list");
  execFileSync("java", ["-jar", JAR, "sigs", raw, path.join(WORK, "sigs.json")], { stdio: "inherit" });
  const sigs = JSON.parse(fs.readFileSync(path.join(WORK, "sigs.json")));
  log("kits:", sigs.extra.length, "from Exodus,", sigs.version);
  return sigs;
}

// ---------- 2. catalogue ----------
async function charts(state) {
  const cats = [undefined, ...Object.values(gplay.category).filter(c => c !== "APPLICATION" && c !== "GAME")];
  const rank = new Map();
  let calls = 0;
  for (const category of cats) {
    for (const collection of [gplay.collection.TOP_FREE, gplay.collection.GROSSING]) {
      if (!category && collection === gplay.collection.GROSSING) continue;
      try {
        const list = await gplay.list({ collection, category, country: "gb", lang: "en", num: 200 });
        calls++;
        list.forEach((a, i) => {
          const score = i + (category ? 40 : 0) + (collection === gplay.collection.GROSSING ? 60 : 0);
          const prev = rank.get(a.appId);
          if (!prev || score < prev.score) rank.set(a.appId, { score, a, category });
        });
      } catch (e) { /* some categories have no chart */ }
      await sleep(250);
    }
  }
  const top = [...rank.values()].sort((x, y) => x.score - y.score).slice(0, PLAY_MAX);
  for (const [i, { a, category }] of top.entries()) {
    const s = (state.apps[a.appId] ||= {});
    s.play = { ...(s.play || {}), name: a.title, dev: a.developer, icon: a.icon, cat: s.play?.cat || category || "", rank: i, seen: TODAY };
  }
  for (const [p, s] of Object.entries(state.apps)) if (s.play && daysAgo(s.play.seen) > 30) delete s.play;
  log("charts:", calls, "lists,", top.length, "apps");
}

async function fdroid(state) {
  const r = await get("https://f-droid.org/repo/index-v2.json");
  if (!r || !r.ok) { log("F-Droid index unavailable, keeping last copy"); return; }
  const idx = await r.json();
  const pick = o => o && (o["en-GB"] ?? o["en-US"] ?? o.en ?? Object.values(o)[0]);
  let n = 0;
  for (const [p, a] of Object.entries(idx.packages)) {
    const vs = Object.values(a.versions || {});
    if (!vs.length) continue;
    const v = vs.reduce((x, y) => (y.manifest.versionCode > x.manifest.versionCode ? y : x));
    const s = (state.apps[p] ||= {});
    s.fd = {
      name: pick(a.metadata.name) || p, dev: a.metadata.authorName || "", summary: pick(a.metadata.summary) || "",
      icon: pick(a.metadata.icon)?.name || "", cat: (a.metadata.categories || [])[0] || "",
      ver: v.manifest.versionName || "", vc: v.manifest.versionCode,
      perms: (v.manifest.usesPermission || []).map(x => x.name),
      af: Object.keys(v.antiFeatures || {}), seen: TODAY,
    };
    n++;
  }
  for (const s of Object.values(state.apps)) if (s.fd && s.fd.seen !== TODAY) delete s.fd;
  log("F-Droid:", n, "apps");
}

// ---------- 3. Play details and Data safety ----------
async function details(state) {
  const todo = Object.entries(state.apps).filter(([, s]) => s.play && daysAgo(s.play.detailsAt) > 14)
    .sort((a, b) => (a[1].play.detailsAt ? 1 : 0) - (b[1].play.detailsAt ? 1 : 0) || a[1].play.rank - b[1].play.rank)
    .slice(0, CAP("DETAILS", 900));
  let n = 0;
  for (const [p, s] of todo) {
    if (left() < 0.7 * BUDGET) break;
    try {
      const d = await gplay.app({ appId: p, country: "gb", lang: "en" });
      Object.assign(s.play, { name: d.title, dev: d.developer, icon: d.icon, cat: d.genre, installs: d.minInstalls || 0,
        ver: d.version || "", updated: d.updated || 0, detailsAt: TODAY });
      n++;
    } catch (e) { s.play.detailsAt = TODAY; }
    await sleep(200);
  }
  log("details:", n);
}

async function dataSafety(state) {
  const todo = Object.entries(state.apps).filter(([, s]) => s.play && daysAgo(s.play.dsAt) > 30)
    .sort((a, b) => a[1].play.rank - b[1].play.rank).slice(0, CAP("DS", 700));
  let n = 0;
  for (const [p, s] of todo) {
    if (left() < 0.62 * BUDGET) break;
    try {
      const d = await gplay.datasafety({ appId: p, lang: "en" });
      const types = l => [...new Set((l || []).map(x => x.type).filter(Boolean))];
      s.play.ds = { shared: types(d.sharedData), collected: types(d.collectedData),
        enc: (d.securityPractices || []).some(x => /encrypt/i.test(x.practice || "")),
        del: (d.securityPractices || []).some(x => /delet/i.test(x.practice || "")) };
      n++;
    } catch (e) { /* no section */ }
    s.play.dsAt = TODAY;
    await sleep(200);
  }
  log("data safety:", n);
}

// ---------- 4. Exodus report pages ----------
const text = h => h.replace(/<script[\s\S]*?<\/script>|<style[\s\S]*?<\/style>/g, "").replace(/<[^>]+>/g, "\n")
  .replace(/&amp;/g, "&").replace(/&#39;/g, "'").replace(/&quot;/g, '"').replace(/&lt;/g, "<").replace(/&gt;/g, ">")
  .split("\n").map(l => l.trim()).filter(Boolean);

export function parseExodus(html) {
  const lines = text(html);
  const vm = html.match(/Report for [^<"]+? ([^\s<"]+)(?: -|")/);
  const dateLine = lines.find(l => l.startsWith("Report created on")) || "";
  const dm = dateLine.match(/(\w+)\.? (\d+), (\d{4})/);
  const date = dm ? new Date(`${dm[1].slice(0, 3)} ${dm[2]} ${dm[3]} UTC`).toISOString().slice(0, 10) : TODAY;
  // trackers: ids from the links inside the trackers section
  const a = html.indexOf("of the following trackers in the application");
  const b = html.indexOf("A tracker is a piece of software", a);
  const ids = a >= 0 ? [...new Set([...html.slice(a, b > a ? b : undefined).matchAll(/\/en\/trackers\/(\d+)\//g)].map(m => m[1]))] : [];
  let perms = [];
  const i = lines.indexOf("We have found the following permissions in the application:");
  if (i >= 0) {
    const j = lines.indexOf("The icon", i);
    perms = lines.slice(i + 1, j > i ? j : undefined).filter(l => /^[A-Za-z0-9_.]+$/.test(l) && /[A-Z_]{4,}/.test(l));
  }
  return { ver: vm ? vm[1] : "", date, ids, perms: [...new Set(perms)] };
}

// Exodus asks crawlers to wait 30 seconds between pages (robots.txt Crawl-delay: 30), so this runs alongside the
// other work with its own deadline rather than holding everything up.
async function exodus(state, sigs, deadline) {
  const todo = Object.entries(state.apps).filter(([, s]) => {
    if (!s.play || (s.own && daysAgo(s.own.at) < 30)) return false; // our own scan is better
    const e = s.exo, ver = s.play?.ver || s.fd?.ver;
    if (!e) return true;
    if (e.none) return daysAgo(e.at) > 14;
    return ver && e.ver !== ver && daysAgo(e.at) > 7;
  }).sort((a, b) => (a[1].exo ? 1 : 0) - (b[1].exo ? 1 : 0) || (a[1].play?.rank ?? 9e9) - (b[1].play?.rank ?? 9e9))
    .slice(0, CAP("EXODUS", 900));
  let n = 0, miss = 0;
  for (const [p, s] of todo) {
    if (Date.now() > deadline - 31_000) break;
    const r = await get(`https://reports.exodus-privacy.eu.org/en/reports/${encodeURIComponent(p)}/latest/`);
    if (!r) break;
    if (r.status === 404) { s.exo = { none: true, at: TODAY }; miss++; }
    else {
      const x = parseExodus(await r.text());
      s.exo = { ver: x.ver, date: x.date, at: TODAY, perms: x.perms, kits: [...new Set(x.ids.map(id => sigs.exodusMap[id]).filter(Boolean))] };
      n++;
    }
    await sleep(30_500);
  }
  log("Exodus:", n, "reports,", miss, "not checked by Exodus");
}

// ---------- 5. our own scans ----------
let apkeepErrors = 0;
function apkeep(p, dir, source = process.env.APK_SOURCE || "apk-pure") {
  try {
    const out = execFileSync("./apkeep", ["-a", p, "-d", source, dir], { stdio: "pipe", timeout: 180_000 }).toString();
    if (!fs.readdirSync(dir).length && apkeepErrors++ < 3) log("apkeep", p, "gave nothing:", out.slice(0, 300));
  } catch (e) {
    if (apkeepErrors++ < 3) log("apkeep", p, "failed:", String(e.stderr || e.message).slice(0, 400));
    return [];
  }
  const files = fs.readdirSync(dir).map(f => path.join(dir, f));
  const apks = [];
  for (const f of files) {
    if (f.endsWith(".apk")) apks.push(f);
    else if (f.endsWith(".xapk") || f.endsWith(".apks")) {
      const x = path.join(dir, "x"); fs.mkdirSync(x, { recursive: true });
      try { execFileSync("unzip", ["-q", "-o", f, "*.apk", "-d", x]); } catch (e) { continue; }
      const inner = fs.readdirSync(x).filter(n => n.endsWith(".apk")).map(n => path.join(x, n));
      const base = inner.find(n => /base\.apk$|\/[^/]*\.[^/]*\.apk$/.test(n) && !/config\.|split_/.test(n)) || inner.sort((a, b) => fs.statSync(b).size - fs.statSync(a).size)[0];
      if (base) apks.push(base, ...inner.filter(n => n !== base));
    }
  }
  return apks;
}

async function ownScans(state) {
  if (!fs.existsSync("./apkeep")) { log("no apkeep, skipping own scans"); return; }
  const todo = Object.entries(state.apps).filter(([, s]) => s.play && (!s.own || (s.play.ver && s.own.ver !== s.play.ver && daysAgo(s.own.at) > 7)) && !(s.ownFail && daysAgo(s.ownFail) < 10))
    .sort((a, b) => a[1].play.rank - b[1].play.rank).slice(0, CAP("OWN", 400));
  let n = 0, fail = 0;
  for (const [p, s] of todo) {
    if (left() < 0.18 * BUDGET) break;
    if (n === 0 && fail >= 6) { log("own scans: the APK source isn't answering today, stopping without marking apps"); todo.slice(0, 6).forEach(([, x]) => delete x.ownFail); break; }
    const dir = path.join(WORK, "apk", p.replace(/[^A-Za-z0-9._-]/g, "_"));
    fs.rmSync(dir, { recursive: true, force: true }); fs.mkdirSync(dir, { recursive: true });
    try {
      const apks = apkeep(p, dir);
      if (!apks.length) { s.ownFail = TODAY; fail++; continue; }
      const xml = execFileSync(APKANALYZER, ["manifest", "print", apks[0]], { maxBuffer: 64 << 20, stdio: ["ignore", "pipe", "ignore"] });
      const mf = path.join(dir, "m.xml"); fs.writeFileSync(mf, xml);
      const out = JSON.parse(execFileSync("java", ["-Xmx1500m", "-jar", JAR, "scan", path.join(WORK, "sigs.json"), mf, ...apks], { maxBuffer: 64 << 20, timeout: 240_000 }).toString().split("\n").filter(l => l.startsWith("{")).pop());
      if (out.pkg !== p) { s.ownFail = TODAY; fail++; continue; }
      s.own = { ver: out.ver, vc: out.vc, at: TODAY, perms: out.perms, hits: out.hits, open: out.open, failed: out.failed, target: out.target };
      delete s.ownFail;
      n++;
    } catch (e) { s.ownFail = TODAY; fail++; }
    finally { fs.rmSync(dir, { recursive: true, force: true }); }
  }
  log("own scans:", n, "scanned,", fail, "couldn't be fetched");
}

// ---------- 6. scores ----------
function choose(s, sigs) {
  const kind = id => (sigs.kinds[id] || "TRACKER");
  if (s.own) {
    const ads = s.own.hits.filter(h => kind(h[0]) === "ADS"), trk = s.own.hits.filter(h => kind(h[0]) !== "ADS");
    return { src: "own", at: s.own.at, ver: s.own.ver, perms: s.own.perms, ads, trk, open: s.own.open, failed: s.own.failed };
  }
  if (s.exo && !s.exo.none) {
    const ads = s.exo.kits.filter(id => kind(id) === "ADS").map(id => [id, 0]), trk = s.exo.kits.filter(id => kind(id) !== "ADS").map(id => [id, 0]);
    return { src: "exodus", at: s.exo.date, ver: s.exo.ver, perms: s.exo.perms, ads, trk };
  }
  if (s.fd) return { src: "fdroid", at: TODAY, ver: s.fd.ver, perms: s.fd.perms, ads: [], trk: [], af: s.fd.af };
  return null;
}

function score(entries) {
  const input = entries.map((e, i) => ({ key: i, perms: e.perms, ads: e.ads.length, trk: e.trk.length, open: e.open || 0, failed: e.failed || [] }));
  fs.writeFileSync(path.join(WORK, "score-in.json"), JSON.stringify(input));
  execFileSync("java", ["-jar", JAR, "score", path.join(WORK, "score-in.json"), path.join(WORK, "score-out.json")], { stdio: "inherit" });
  return JSON.parse(fs.readFileSync(path.join(WORK, "score-out.json")));
}

// ---------- 7. pictures ----------
// A bundle is: 4-byte header length, a JSON header {name: [offset, length]}, then the pictures one after another.
function bundle(map) {
  const head = {}; let off = 0; const parts = [];
  for (const [k, buf] of Object.entries(map).sort()) { head[k] = [off, buf.length]; off += buf.length; parts.push(buf); }
  const h = Buffer.from(JSON.stringify(head)); const len = Buffer.alloc(4); len.writeUInt32BE(h.length);
  return Buffer.concat([len, h, ...parts]);
}
function unbundle(buf) {
  const n = buf.readUInt32BE(0); const head = JSON.parse(buf.subarray(4, 4 + n)); const base = 4 + n; const out = {};
  for (const [k, [o, l]] of Object.entries(head)) out[k] = buf.subarray(base + o, base + o + l);
  return out;
}

async function picture(url, size, format) {
  const r = await get(url);
  if (!r || !r.ok) return null;
  try {
    const img = sharp(Buffer.from(await r.arrayBuffer())).resize(size, size, { fit: "contain", background: { r: 0, g: 0, b: 0, alpha: 0 } });
    return format === "png" ? await img.png({ compressionLevel: 9, palette: true }).toBuffer() : await img.webp({ quality: 78 }).toBuffer();
  } catch (e) { return null; }
}

async function previous(file) {
  if (!file) return null;
  if (DRY) { const f = path.join(OUT, file); return fs.existsSync(f) ? fs.readFileSync(f) : null; }
  const r = await get(`${SITE}/xray/pack/${file}`);
  return r && r.ok ? Buffer.from(await r.arrayBuffer()) : null;
}

async function logos(state, sigs, prevIndex) {
  const brands = { ...sigs.builtinBrands, ...sigs.brands };
  const old = prevIndex?.logos ? unbundle((await previous(prevIndex.logos.file)) || bundle({})) : {};
  const byDomain = {};
  for (const [id, b] of Object.entries(brands)) if (b.domain) (byDomain[b.domain] ||= []).push(id);
  let fetched = 0;
  const jobs = Object.entries(byDomain).filter(([domain, ids]) => {
    const st = state.logos[domain];
    return !(st && daysAgo(st.at) < 30 && ids.every(id => old[id] || st.none));
  });
  async function one([domain, ids]) {
    let best = null;
    for (const u of [`https://${domain}/apple-touch-icon.png`, `https://www.google.com/s2/favicons?domain=${domain}&sz=128`]) {
      const r = await get(u, { timeout: 8000 });
      if (!r || !r.ok) continue;
      try {
        const buf = Buffer.from(await r.arrayBuffer());
        const m = await sharp(buf).metadata();
        if (!best || (m.width || 0) > best.w) best = { buf, w: m.width || 0 };
        if (best.w >= 96) break;
      } catch (e) { /* not a picture */ }
    }
    if (best && best.w >= 32) {
      const png = await sharp(best.buf).resize(96, 96, { fit: "contain", background: { r: 255, g: 255, b: 255, alpha: 0 } }).png({ compressionLevel: 9 }).toBuffer();
      ids.forEach(id => { old[id] = png; });
      state.logos[domain] = { at: TODAY }; fetched++;
    } else state.logos[domain] = { at: TODAY, none: true };
  }
  for (let i = 0; i < jobs.length; i += 8) {
    if (left() < 0.08 * BUDGET) break;
    await Promise.all(jobs.slice(i, i + 8).map(one));
  }
  for (const id of Object.keys(old)) if (!brands[id]) delete old[id];
  log("logos:", Object.keys(old).length, "kits have a logo,", fetched, "fetched today");
  return bundle(old);
}

// ---------- 8. the pack ----------
const BUCKETS = 64;
const bucketOf = p => parseInt(sha(p).slice(0, 4), 16) % BUCKETS;

const BYTES = new Map(); // file name -> bytes, for uploading
async function put(dir, buf, files) {
  const name = `${dir}/${sha(buf)}.bin`;
  files.push({ file: name, sha256: sha(buf), size: buf.length });
  BYTES.set(name, buf);
  if (DRY) { fs.mkdirSync(path.join(OUT, dir), { recursive: true }); fs.writeFileSync(path.join(OUT, name), buf); }
  return { file: name, sha256: sha(buf), size: buf.length };
}

async function main() {
  const state = await loadState();
  const prevIndex = state.index || null;
  log("state:", Object.keys(state.apps).length, "apps remembered");
  if (state.ownFailReset !== 2) { Object.values(state.apps).forEach(s => delete s.ownFail); state.ownFailReset = 2; } // first run's failures were the source, not the apps

  const sigs = await kits(state);
  sigs.kinds = { ...sigs.builtinKinds };
  sigs.extra.forEach(e => { sigs.kinds[e.id] ||= e.kind; });

  await charts(state);
  await fdroid(state);
  const exo = exodus(state, sigs, T0 + 0.84 * BUDGET);
  await details(state);
  await dataSafety(state);
  await ownScans(state);
  await exo;
  await saveState(state); // keep the expensive work even if packing fails

  // catalogue entries
  const apps = Object.entries(state.apps).filter(([, s]) => s.play || s.fd);
  const chosen = apps.map(([p, s]) => [p, s, choose(s, sigs)]);
  const scored = score(chosen.filter(c => c[2]).map(c => c[2]));
  let k = 0;
  const entries = [];
  for (const [p, s, c] of chosen) {
    const sc = c ? scored[k++] : null;
    const e = {
      p, n: s.play?.name || s.fd?.name || p, d: s.play?.dev || s.fd?.dev || "", c: s.play?.cat || s.fd?.cat || "",
      i: s.play?.installs || 0, r: s.play ? s.play.rank : null, st: [s.play && "play", s.fd && "fdroid"].filter(Boolean),
      v: s.play?.ver || s.fd?.ver || "",
    };
    if (s.fd?.summary) e.sm = s.fd.summary.slice(0, 120);
    if (s.fd) e.fv = s.fd.vc; // F-Droid version code: the phone can fetch https://f-droid.org/repo/<pkg>_<fv>.apk
    if (c) {
      Object.assign(e, { src: c.src, at: c.at, cv: c.ver, s: sc.score, l: sc.lines,
        pm: c.perms.map(x => x.replace(/^android\.permission\./, "")), ad: c.ads, tk: c.trk });
      if (c.open) e.o = c.open;
      if (c.failed?.length) e.f = c.failed;
      if (c.af?.length) e.af = c.af;
      // An F-Droid listing has had no code check: its kits are unknown, not zero, and its score covers permissions only.
      if (c.src === "fdroid") { e.ku = 1; delete e.ad; delete e.tk; }
    }
    if (s.play?.ds) e.ds = s.play.ds;
    if (s.exo && !s.exo.none && c?.src !== "exodus") e.ex = 1; // Exodus has a report too
    entries.push(e);
  }
  log("catalogue:", entries.length, "apps,", entries.filter(e => e.s != null).length, "with a score");

  const files = [];
  // company logos first: there are only a few hundred and they show on every X-ray page
  const logoFile = await put("l", await logos(state, sigs, prevIndex), files);
  // icons: rebuild only buckets whose icons changed
  const shards = [], iconFiles = [];
  const names = [];
  const prevIcons = Object.fromEntries((prevIndex?.icons || []).map(f => [f.b, f]));
  const byBucket = Array.from({ length: BUCKETS }, () => []);
  entries.forEach(e => byBucket[bucketOf(e.p)].push(e));
  let iconsFetched = 0;
  for (let b = 0; b < BUCKETS; b++) {
    const list = byBucket[b].sort((x, y) => x.p.localeCompare(y.p));
    const shard = gzipSync(JSON.stringify(list));
    shards.push({ b, n: list.length, ...(await put("c", shard, files)) });
    // icons
    const prevFile = prevIcons[b];
    const icons = prevFile ? unbundle((await previous(prevFile.file)) || bundle({})) : {};
    let changed = !prevFile;
    const need = [];
    for (const e of list) {
      const s = state.apps[e.p];
      const src = s.play?.icon ? s.play.icon.replace(/=[a-z0-9-]+$/i, "") + "=s96" : s.fd?.icon ? `https://f-droid.org/repo${s.fd.icon}` : null;
      if (src && !(icons[e.p] && s.iconSrc === src)) need.push([e.p, s, src]);
    }
    for (let j = 0; j < need.length; j += 12) {
      if (left() < 0.03 * BUDGET || iconsFetched >= CAP("ICONS", 1e9)) break;
      await Promise.all(need.slice(j, j + 12).map(async ([p, s, src]) => {
        const img = await picture(src, 72, "webp");
        if (img) { icons[p] = img; s.iconSrc = src; changed = true; iconsFetched++; }
      }));
    }
    for (const p of Object.keys(icons)) if (!list.some(e => e.p === p)) { delete icons[p]; changed = true; }
    if (!changed && prevFile) { iconFiles.push(prevFile); files.push(prevFile); }
    else iconFiles.push({ b, n: Object.keys(icons).length, ...(await put("i", bundle(icons), files)) });
    for (const e of list) names.push([e.p, e.n, e.d, e.s ?? -1, e.i, b, e.c, e.st.includes("fdroid") ? 1 : 0]);
  }
  log("icons:", iconsFetched, "fetched today");

  const sigsFile = await put("k", gzipSync(JSON.stringify({ version: sigs.version, extra: sigs.extra, brands: sigs.brands })), files);
  names.sort((x, y) => (y[4] - x[4]) || x[1].localeCompare(y[1]));
  const namesFile = await put("n", gzipSync(JSON.stringify(names)), files);

  const index = {
    v: 1, generated: new Date().toISOString(), date: TODAY, count: entries.length,
    scored: entries.filter(e => e.s != null).length,
    buckets: BUCKETS, sigs: sigsFile, logos: logoFile, names: namesFile, shards, icons: iconFiles,
    sources: { exodus: "Exodus Privacy, https://exodus-privacy.eu.org/, Open Database License (ODbL) v1.0", fdroid: "F-Droid", play: "Google Play" },
  };
  const indexBuf = Buffer.from(JSON.stringify(index));

  if (DRY) { fs.writeFileSync(path.join(OUT, "index.json"), indexBuf); log("dry run: pack in", OUT); }
  else {
    const have = new Set((await (await admin("GET", "op=have")).json()).have);
    let up = 0;
    for (const f of files) {
      if (have.has(f.file)) continue;
      const body = BYTES.get(f.file) || (await previous(f.file));
      if (!body) throw new Error("lost " + f.file);
      const r = await admin("PUT", `key=${encodeURIComponent(f.file)}`, body);
      if (!r.ok) throw new Error(`upload ${f.file}: ${r.status} ${await r.text()}`);
      up++;
    }
    log("uploaded", up, "new files of", files.length);
    const pub = await admin("POST", "op=publish", indexBuf, "application/json");
    if (!pub.ok) throw new Error("publish: " + pub.status + " " + (await pub.text()));
    log("published", await pub.text());
    const keep = new Set([...files.map(f => f.file), ...(state.prevFiles || [])]);
    const pr = await admin("POST", "op=prune", JSON.stringify({ keep: [...keep] }), "application/json");
    log("pruned", await pr.text());
    state.prevFiles = files.map(f => f.file);
  }
  state.index = index;
  await saveState(state);
  log("done");
}

main().catch(e => { console.error(e); process.exit(1); });
