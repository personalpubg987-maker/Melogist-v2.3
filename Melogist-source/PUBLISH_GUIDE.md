# Octavia — apne GitHub se update publish karne ka guide

App ka in-app updater, changelog aur "Share app APK" ab aapke repo pe point karte hain:

```
https://github.com/gtav527724-sys/octavia-v1.1
API: https://api.github.com/repos/gtav527724-sys/octavia-v1.1/releases
```

Matlab: **aap apne repo pe Release publish karenge to app me update aayega** — Metrolist ke
repo se ab kuch nahi aata (updater cache bhi reset kar diya gaya hai, `github-releases-octavia-v1`).

---

## 1. Release publish karne ka tareeqa (manual)

1. Naya APK banayein (neeche section 4 dekhein) — **wahi keystore** use karke.
2. `androidApp/build.gradle.kts` me `versionCode` +1 karein (abhi `155` hai → `156`, phir `157`…).
   Android purane versionCode wala APK update ke roop me accept nahi karta.
3. `gradle.properties` me `appVersion` badhayein, jaise `1.1.1`.
4. GitHub pe repo me **Create a new release**:
   - **Tag:** `v1.1.1` ← zaroori: **teen hisse** (MAJOR.MINOR.PATCH).
     `v1.1` ya `1.1` chalega NAHI — app ka version parser sirf `v?X.Y.Z` samajhta hai,
     warna release ignore ho jaati hai.
   - **Title:** `Octavia 1.1.1`
   - **Description:** yahi changelog app me dikhega (Markdown chalega).
   - **Asset:** APK upload karein.

### APK asset ke rules (code se verified)

| Rule | Wajah |
|---|---|
| Naam `.apk` pe khatam ho | filter |
| Naam me `debug`, `unsigned`, `unaligned`, `test`, `benchmark` **na ho** | `BLOCKED_APK_MARKERS` |
| Behtar naam: `Octavia.apk`, `Octavia-release.apk`, `Octavia-Android-release.apk`, `androidApp-release.apk`, `octavia-android-1.1.1.apk` | `PREFERRED_APK_NAMES` (isi tarteeb se chunta hai) |
| Release **draft na ho**, aur stable chahiye to **pre-release mark na karein** | `isPublishedStable` |
| SHA-256 digest GitHub khud generate karta hai — alag se checksum upload karne ki zaroorat nahi | `asset.digest` verify hota hai |

Download hone ke baad file `Octavia-1.1.1.apk` ke naam se save hoti hai.

### Update tabhi install hoga jab signature same ho ⚠️

App download ke baad **signature verify** karti hai: installed APK ke signers aur naye APK ke
signers match hone chahiye. Isliye **har release usi keystore se sign karein**:

```
keystore/octavia.keystore
alias = octavia     store password = octavia     key password = octavia
CN=Raza, OU=Octavia, O=Octavia, L=Karachi, ST=Sindh, C=PK
```

Ye keystore **safe rakhain** (Google Drive/private repo). Agar kho gaya to users ko app
uninstall karke dobara install karni padegi (data chala jayega).

---

## 2. Changelog / update history

- App ki **Settings → Updates** me "Changelogs" section aapke repo ki releases se aata hai
  (`releases?per_page=50`). Upstream Metrolist ki history ab **nahi dikhti**.
- Abhi aapke repo me koi release nahi hai, isliye section khali (hide) rahega — pehli release
  publish karte hi sync ho jaayega.
- `docs/changelog.md` repo ke liye fresh Octavia changelog se replace kar diya gaya hai
  (ye file APK me package nahi hoti).

---

## 3. Share app APK

Settings → Updates → **Share app** → **Share app APK** ab installed APK ko
`Octavia-<version>.apk` ke naam se share karta hai (pehle `metrolist-<random>.apk` banta tha).
Iske liye GitHub ki zaroorat nahi — seedha phone se APK share hota hai.

---

## 4. APK banana

### A) Computer pe (recommended)

Requirements: **JDK 25.0.5.1+**, Android SDK `platforms;android-37.2` + `ndk;30.0.16248370`,
8 GB+ RAM.

```bash
git submodule update --init --recursive     # metroproto + libopus
export JAVA_HOME=/path/to/jdk-25
export ANDROID_HOME=/path/to/android-sdk
export KEYSTORE_PATH=keystore/octavia.keystore
export KEYSTORE_PASSWORD=octavia
export KEY_ALIAS=octavia
export KEY_PASSWORD=octavia
./gradlew :androidApp:assembleRelease
# -> androidApp/build/outputs/apk/release/androidApp-release.apk
```

### B) GitHub Actions (khud build + release)

`.github/workflows/octavia-release.yml` add kiya gaya hai. Aapko repo me ye **secrets** daalne hain
(Settings → Secrets and variables → Actions):

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | `base64 -w0 keystore/octavia.keystore` ka output |
| `KEYSTORE_PASSWORD` | `octavia` (ya apna naya) |
| `KEY_ALIAS` | `octavia` |
| `KEY_PASSWORD` | `octavia` |

Phir tag push karein:

```bash
git tag v1.1.1
git push origin v1.1.1
```

Workflow APK build karke usi tag pe Release bana dega (asset: `Octavia-release.apk`).

> Note: agar aap ye source kisi **naye repo** me daalna chahein to theek hai, lekin app me
> updater URL `gtav527724-sys/octavia-v1.1` pe hardcoded hai. Repo ka naam badalna ho to
> mujhe batayein — main URL update karke dobara build kar dunga.

---

## 5. Abhi kya karna hai (short version)

1. Ye poora source (`Octavia-Metrolist-source.zip`) apne repo `octavia-v1.1` me push karein
   (purani scratch-Octavia files hata kar, ya naye repo me — phir mujhe URL bata dein).
2. 4 secrets add karein (upar table).
3. `git tag v1.1.0 && git push origin v1.1.0` → Actions APK build karega → Release ban jaayegi.
4. Uske baad har naye version pe: `versionCode` +1, `appVersion` bump, naya tag push.
   App me **Settings → Updates → Check for updates** pe wo update aa jaayegi.

---

## Melogist v1.2.0 — Play Store upload notes (FINAL)

1. **AAB upload karein, APK nahi.** Play Console nayi apps ke liye sirf Android App Bundle
   accept karta hai. Build se `androidApp/build/outputs/bundle/release/androidApp-release.aab`
   milta hai (signed usi keystore se). APK sirf direct install / GitHub release ke liye hai.
2. **Tag format:** `v1.2.0` (teen hisse zaroori) → `git tag v1.2.0 && git push origin v1.2.0`.
   GitHub Actions (`octavia-release.yml`) APK+AAB bana kar Release par attach kar dega.
3. **Signing:** wahi `keystore/octavia.keystore` (CN=Raza). Play Console me ab **upload key**
   yahi rahegi; Play App Signing key Google manage karega (default). Key khoi to app ka
   update kabhi install nahi hoga — backup zaroor rakhein.
4. **versionCode 157 / versionName 1.2.0** — har naye upload se pehle versionCode barhayein.
5. **Play Protect warning sideload par normal hai:** bahar se install kiye gaye har naye
   developer ke APK par Play Protect scan warning dikha sakta hai (real Metrolist ke purane
   builds par reputation ki wajah se nahi aati thi). Jab app Play Store par live ho kar
   **Store se** install hogi to koi warning/error nahi aayegi. Internal testing track se
   install karne par bhi warning nahi aati.
6. **Data safety form:** app YouTube/Last.fm/etc. services se content lati hai; form me
   "audio playback, no personal data collection by app itself" mark karein; Discord/OpenRouter
   user ke apne accounts hain (optional features).
7. **Content rating:** music streaming = IARC questionnaire me "apps with user-generated
   content nahi" → rating straightforward hai.
