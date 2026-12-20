# X-Ray security

This page explains how X-Ray checks apps, in plain terms, with pointers to the code so anyone can check it.

## What X-Ray does

X-Ray looks inside apps on your phone, or APK files you choose, for advertising kits, trackers, risky permissions and security weaknesses. The checking is done on the phone (`engine/`, `app/src/main/java/com/jonjackson/xray/core/`).

## What goes online

- The daily data pack from torusapps.com (tracker data from Exodus Privacy, used under ODbL 1.0). It is checked before use.
- When you ask X-Ray to check an app before installing it, it downloads that app's APK from the store you pick. Nothing about you or your apps is sent.

## What X-Ray keeps

Checked APK files stay in X-Ray's own storage until you clear them; your original files aren't changed. An optional fingerprint or screen-lock check guards the app, screens are hidden from screenshots and the recent-apps preview, and Android backup is switched off.

## Permissions

The list of installed apps (to check them), internet (the data pack and APK downloads you ask for), notifications and fingerprint (optional). No adverts, trackers or analytics.

## Check the APK matches this code

Every release is checked automatically: the **Verify release** workflow builds X-Ray from this source and compares every file inside the published APK with its own build. The only files allowed to differ are the signature files, which only the original signing key can make, and Android's start-up speed hints in `assets/dexopt/`, which the build tools write slightly differently on each machine. You can run the same check yourself with `.github/verify_apk.py`.

## Reporting a problem

If you find a security problem, please email **hello@torusapps.com** with "X-Ray security" in the subject, rather than opening a public issue. Reports are read by the developer, and confirmed issues are fixed and credited (with your permission) on torusapps.com.
