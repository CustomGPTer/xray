// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
// The public side of X-Ray's daily pack: https://torusapps.com/xray/pack/<file>
// Nothing is counted or logged here, and the phone sends nothing about itself.
import { signingKey } from "../../admin/xray-pack.js";

const TYPES = { "index.json": "application/json", "index.sig": "text/plain", "pack.pub": "text/plain" };

export async function onRequest({ request, params, env }) {
  if (request.method !== "GET" && request.method !== "HEAD") return new Response("Method not allowed", { status: 405 });
  const key = (Array.isArray(params.path) ? params.path : []).join("/");
  if (key === "pack.pub") {
    await signingKey(env);
    const row = await env.DB.prepare("SELECT value FROM xray_keys WHERE name = 'pack-public'").first();
    return new Response(row.value, { headers: { "Content-Type": "text/plain", "Cache-Control": "public, max-age=3600" } });
  }
  if (!/^(index\.json|index\.sig|[a-z]+\/[0-9a-f]{64}\.bin)$/.test(key)) return new Response("Not found", { status: 404 });
  const obj = await env.APKS.get("xray-pack/" + key);
  if (!obj) return new Response("Not found", { status: 404 });
  const named = key.endsWith(".bin");
  const headers = new Headers({
    "Content-Type": TYPES[key] || "application/octet-stream",
    // Pack files are named by their content, so they never change; the index is checked daily.
    "Cache-Control": named ? "public, max-age=31536000, immutable" : "public, max-age=900",
    "ETag": obj.httpEtag,
    "Content-Length": String(obj.size),
  });
  return new Response(request.method === "HEAD" ? null : obj.body, { headers });
}
