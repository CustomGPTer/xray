// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
// X-Ray's daily pack. Called only by the xray-pack GitHub job (see ../_xray_auth.js).
//   PUT  /admin/xray-pack?key=<file>      store one pack file (files are named by their SHA-256, so never overwritten)
//   GET  /admin/xray-pack?key=state       the job's private notes from last time
//   PUT  /admin/xray-pack?key=state       save them
//   POST /admin/xray-pack?op=publish      body = index.json: checked, signed here, then made live
//   POST /admin/xray-pack?op=prune        body = {"keep":[files]}: removes old files nobody needs
// The signing key is made here the first time and kept in the D1 database. Only its public half ever leaves.
import { fromXrayJob } from "../_xray_auth.js";

const json = (o, s = 200) => new Response(JSON.stringify(o), { status: s, headers: { "Content-Type": "application/json", "Cache-Control": "no-store" } });
const hex = b => [...new Uint8Array(b)].map(x => x.toString(16).padStart(2, "0")).join("");
const b64 = b => btoa(String.fromCharCode(...new Uint8Array(b)));
const unb64 = s => Uint8Array.from(atob(s), c => c.charCodeAt(0));

export async function signingKey(env) {
  await env.DB.prepare("CREATE TABLE IF NOT EXISTS xray_keys (name TEXT PRIMARY KEY, value TEXT NOT NULL)").run();
  let row = await env.DB.prepare("SELECT value FROM xray_keys WHERE name = 'pack-private'").first();
  if (!row) {
    const kp = await crypto.subtle.generateKey({ name: "ECDSA", namedCurve: "P-256" }, true, ["sign", "verify"]);
    const priv = b64(await crypto.subtle.exportKey("pkcs8", kp.privateKey));
    const pub = b64(await crypto.subtle.exportKey("spki", kp.publicKey));
    await env.DB.batch([
      env.DB.prepare("INSERT OR IGNORE INTO xray_keys (name, value) VALUES ('pack-private', ?1)").bind(priv),
      env.DB.prepare("INSERT OR IGNORE INTO xray_keys (name, value) VALUES ('pack-public', ?1)").bind(pub),
    ]);
    row = await env.DB.prepare("SELECT value FROM xray_keys WHERE name = 'pack-private'").first();
  }
  return crypto.subtle.importKey("pkcs8", unb64(row.value), { name: "ECDSA", namedCurve: "P-256" }, false, ["sign"]);
}

export async function onRequest({ request, env }) {
  if (!(await fromXrayJob(request))) return json({ error: "Not allowed" }, 403);
  const url = new URL(request.url);
  const key = url.searchParams.get("key");
  const op = url.searchParams.get("op");

  if (key === "state") {
    if (request.method === "GET") {
      const o = await env.APKS.get("xray-state/state.json.gz");
      return o ? new Response(o.body, { headers: { "Content-Type": "application/gzip" } }) : json({ none: true }, 404);
    }
    if (request.method === "PUT") {
      await env.APKS.put("xray-state/state.json.gz", request.body);
      return json({ ok: true });
    }
  }

  if (request.method === "PUT" && key) {
    if (!/^[a-z]+\/[0-9a-f]{64}\.bin$/.test(key)) return json({ error: "Bad name" }, 400);
    const body = await request.arrayBuffer();
    const sha = hex(await crypto.subtle.digest("SHA-256", body));
    if (sha !== key.split("/")[1].slice(0, 64)) return json({ error: "Content does not match its name" }, 400);
    if (!(await env.APKS.head("xray-pack/" + key))) await env.APKS.put("xray-pack/" + key, body, { sha256: sha });
    return json({ ok: true, key, size: body.byteLength });
  }

  if (request.method === "GET" && op === "have") {
    const have = [];
    let cursor;
    do {
      const l = await env.APKS.list({ prefix: "xray-pack/", cursor, limit: 1000 });
      l.objects.forEach(o => have.push(o.key.slice(10)));
      cursor = l.truncated ? l.cursor : undefined;
    } while (cursor);
    return json({ have });
  }

  if (request.method === "POST" && op === "publish") {
    const body = new Uint8Array(await request.arrayBuffer());
    const index = JSON.parse(new TextDecoder().decode(body));
    const files = [index.sigs, index.logos, ...index.shards, ...index.icons].filter(Boolean);
    for (const f of files) {
      const h = await env.APKS.head("xray-pack/" + f.file);
      if (!h || h.size !== f.size) return json({ error: "Missing " + f.file }, 409);
    }
    const sig = await crypto.subtle.sign({ name: "ECDSA", hash: "SHA-256" }, await signingKey(env), body);
    await env.APKS.put("xray-pack/index.json", body, { httpMetadata: { contentType: "application/json" } });
    await env.APKS.put("xray-pack/index.sig", b64(sig), { httpMetadata: { contentType: "text/plain" } });
    return json({ ok: true, files: files.length, generated: index.generated });
  }

  if (request.method === "POST" && op === "prune") {
    const keep = new Set((await request.json()).keep);
    const gone = [];
    let cursor;
    do {
      const l = await env.APKS.list({ prefix: "xray-pack/", cursor, limit: 1000 });
      for (const o of l.objects) {
        const k = o.key.slice(10);
        if (k !== "index.json" && k !== "index.sig" && !keep.has(k)) { await env.APKS.delete(o.key); gone.push(k); }
      }
      cursor = l.truncated ? l.cursor : undefined;
    } while (cursor);
    return json({ ok: true, removed: gone.length });
  }

  return json({ error: "Unknown request" }, 400);
}
