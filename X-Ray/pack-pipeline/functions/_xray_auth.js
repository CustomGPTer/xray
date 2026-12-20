// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
// Only X-Ray's own daily job may change the pack. GitHub proves which job is calling with a short-lived
// OpenID Connect token, so no password or key is stored anywhere.
const ISSUER = "https://token.actions.githubusercontent.com";
const AUDIENCE = "torusapps-xray-pack";
const REPO = "CustomGPTer/torusapps";
const WORKFLOW = "CustomGPTer/torusapps/.github/workflows/xray-pack.yml@refs/heads/main";

const b64url = s => Uint8Array.from(atob(s.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((s.length + 3) % 4)), c => c.charCodeAt(0));

let jwks = null, jwksAt = 0;
async function keys() {
  if (!jwks || Date.now() - jwksAt > 3600_000) {
    jwks = (await (await fetch(ISSUER + "/.well-known/jwks")).json()).keys; jwksAt = Date.now();
  }
  return jwks;
}

export async function fromXrayJob(request) {
  const h = request.headers.get("authorization") || "";
  if (!h.startsWith("Bearer ")) return false;
  const [hd, pl, sg] = h.slice(7).split(".");
  if (!sg) return false;
  try {
    const header = JSON.parse(new TextDecoder().decode(b64url(hd)));
    const claims = JSON.parse(new TextDecoder().decode(b64url(pl)));
    if (header.alg !== "RS256") return false;
    const jwk = (await keys()).find(k => k.kid === header.kid);
    if (!jwk) return false;
    const key = await crypto.subtle.importKey("jwk", jwk, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["verify"]);
    const ok = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, b64url(sg), new TextEncoder().encode(hd + "." + pl));
    const now = Date.now() / 1000;
    return ok && claims.iss === ISSUER && claims.aud === AUDIENCE && claims.repository === REPO &&
      claims.ref === "refs/heads/main" && claims.job_workflow_ref === WORKFLOW && claims.exp > now && claims.nbf <= now + 60;
  } catch (e) { return false; }
}
