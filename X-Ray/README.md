# X-Ray (source, private)

Android app `com.jonjackson.xray`. Kotlin, Jetpack Compose, minSdk 29, target 36.

- `app/` the Android app
- `engine/` shared scanner, signatures, brands and scoring (pure Kotlin)
- `packer/` command-line jar the nightly pack job uses so its scores match the phone

The nightly pack builder lives in the torusapps repo (`xray-pack/` and `.github/workflows/xray-pack.yml`).
Signing keys are not in this repository. See the handover notes.
