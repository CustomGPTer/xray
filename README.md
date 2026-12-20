<p align="center"><img src="screens/xray-icon.svg" width="96" height="96" alt="X-Ray icon"></p>

<h1 align="center">X-Ray</h1>

<p align="center"><b>See the trackers and risky permissions inside any app.</b><br>A free Android app. No adverts, no tracking.</p>

<p align="center"><a href="https://torusapps.com/xray/"><b>Download X-Ray APK</b></a> &nbsp;·&nbsp; <a href="https://torusapps.com/apps/">All Torus apps</a> &nbsp;·&nbsp; <a href="https://torusapps.com/xray/privacy/">Privacy policy</a></p>

<p align="center"><img src="screens/xray-1.webp" width="220" alt="X-Ray screen 1"> <img src="screens/xray-2.webp" width="220" alt="X-Ray screen 2"> <img src="screens/xray-3.webp" width="220" alt="X-Ray screen 3"></p>

## Open source

X-Ray is free and open source under the [GNU GPL version 3](LICENSE), with the additional terms in [NOTICE](NOTICE). Anyone can read the code, check what it does and build it themselves.

- **Source code:** the [`X-Ray/`](X-Ray/) folder.
- **How it is secured:** [SECURITY.md](SECURITY.md) explains what it protects against and how.
- **Every release is checked:** the [Verify release](../../actions/workflows/verify.yml) workflow builds X-Ray from this code and confirms the published APK matches it file for file (apart from its signature).
- **Forks are welcome,** but they must keep the credit "Based on X-Ray by Jonathan Jackson – torusapps.com" in their About screen, use their own name and icon, and stay under GPL-3.0.
- **Questions and ideas:** [Torus Apps community](https://github.com/CustomGPTer/torus-community/discussions).

### Build it yourself

JDK 21 and the Android SDK:

```
cd X-Ray
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew :app:assembleRelease
python3 ../.github/verify_apk.py X-Ray.apk app/build/outputs/apk/release/app-release-unsigned.apk
```

Without the signing files the build is left unsigned. The last line compares your build with an APK downloaded from torusapps.com or the Releases page.

## About X-Ray

X-Ray gives any Android app a privacy score from 0 to 100, with the advertising kits, trackers and risky permissions inside it. Check about 10,000 apps before you install them, paste a Google Play, APKPure or F-Droid link, or scan the apps on your phone. Updated daily.

### Before you install

- **Search about 10,000 apps:** The 5,000 most popular Google Play apps plus F-Droid, each with a score, the kits found and the permissions.
- **Paste or share any link:** Google Play, APKPure, APKMirror, F-Droid, Uptodown, Galaxy Store and Aptoide links all work. Share a link to X-Ray straight from the store.
- **Check apps not in the list:** X-Ray can fetch the app file itself, scan it on your phone and delete it. It asks you the first time.
- **What the developer says:** The data safety answers from Google Play, shown next to what X-Ray actually found, and better-scoring alternatives.

### On your phone

- **A score for your phone:** One score from all your apps, with the ones pulling it down and how many have adverts or trackers.
- **Every app ranked:** Sort by risk, filter by adverts, trackers or risky permissions, and show system apps when you want them.
- **What changed:** When an app updates, see the kits and permissions it gained or lost.
- **Check an APK file:** Open or share an .apk, .apks, .xapk or .apkm file to X-Ray it before you install it.

### The X-ray

- **A score out of 100:** Points come off for advertising kits, trackers, risky permissions and open parts other apps can start, with every deduction shown.
- **Real company logos:** Each advertising and tracking kit is shown with its company's logo, what it does and how much of the app's code it takes up.
- **Plain-English permissions:** What each permission lets the app do, and whether you have allowed it.
- **Compare, share and edit:** Compare two apps, share a score card picture, save a PDF report, or open the app in APK Editor.

### Kept up to date

- **A signed daily update:** New scores, kits and logos every day from torusapps.com, checked against a digital signature before use.
- **Wi-Fi only by default:** Choose Wi-Fi only, any connection, or off. Everything already downloaded keeps working offline.
- **Quiet alerts:** A silent notification when a new app is checked, an update adds trackers, or a watched app's score changes. Off until you allow it.
- **Home screen widget:** Your phone's score on your home screen.

## Download the X-Ray APK

- **Official download:** [torusapps.com/xray](https://torusapps.com/xray/), with the app's screens, release notes and privacy X-ray.
- **From GitHub:** the APK is attached to each release on the [Releases page](https://github.com/CustomGPTer/xray/releases).
- **Needs:** Android 10 or later. **Works on:** phones, tablets, foldables.
- **Updates:** the free [Torus Apps](https://torusapps.com/torusapps/) app installs every Torus app and keeps them up to date.

## Privacy

| Adverts | Trackers | Internet access |
| :---: | :---: | :---: |
| None | None | Yes |

Full details: [privacy policy](https://torusapps.com/xray/privacy/) and [terms of use](https://torusapps.com/xray/terms/).

---

X-Ray is developed by Jonathan Jackson and is one of the free Android apps at [Torus Apps](https://torusapps.com/), all with no adverts and no tracking. Questions: [hello@torusapps.com](mailto:hello@torusapps.com).

If it's useful to you, you can [buy me a coffee](https://torusapps.com/coffee?from=github). Even one helps, and nothing is ever locked.
