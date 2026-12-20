# X-Ray daily pack

The X-Ray app (com.jonjackson.xray) downloads one signed pack a day from https://torusapps.com/xray/pack/.
This folder builds it. `.github/workflows/xray-pack.yml` runs it every night at 03:17 UTC; it can also be run by hand from the Actions tab.

**Sources**
- Google Play UK top charts, app details and "Data safety" answers (google-play-scraper).
- F-Droid's public index (every F-Droid app, with permissions and anti-features).
- Exodus Privacy: the public tracker list, and public report pages read at their requested pace (30 seconds between pages, robots.txt Crawl-delay). Exodus data is under the Open Database License (ODbL) v1.0, so the pack and the app name Exodus Privacy as the source.
- Our own scans: the most popular apps are downloaded from APKPure with EFF's apkeep, scanned with packer.jar, then deleted.

**packer.jar** is built from the X-Ray source (`./gradlew :packer:packerJar`). It runs the app's own Kotlin code, so scores here match the phone exactly:
- `java -jar packer.jar sigs exodus_trackers.json sigs.json`
- `java -jar packer.jar scan sigs.json manifest.xml app.apk [split.apk...]`
- `java -jar packer.jar score in.json out.json`

**The pack** (files named by their SHA-256, so they never change once published):
- `index.json` + `index.sig`: ECDSA P-256 / SHA-256 over the exact bytes of index.json, base64. The site signs it; the private key is made by the site the first time and kept in D1 table `xray_keys`. The public key is at `/xray/pack/pack.pub` and is built into the app.
- `c/` 64 catalogue shards (gzip JSON), `i/` 64 icon bundles, `n/` the search names list (gzip JSON), `k/` extra kits and brands (gzip JSON), `l/` company logos bundle.
- A bundle is a 4-byte big-endian header length, a JSON header `{name: [offset, length]}`, then the pictures.

**Uploads** go to `functions/admin/xray-pack.js`, which only accepts this workflow on main (checked with GitHub's OpenID Connect token, see `functions/_xray_auth.js`). The job's working notes live in R2 at `xray-state/state.json.gz`.

**Test locally** without uploading: `DRY=1 BUDGET_MIN=5 CAP_PLAY=100 node build.mjs` (writes to ./out).
