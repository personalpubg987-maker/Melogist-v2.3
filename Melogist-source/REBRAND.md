# Octavia — rebrand of Metrolist

**App name:** Octavia
**Owner / creator:** Raza
**Upstream project:** [Metrolist](https://github.com/MetrolistGroup/Metrolist) by Mo Agamy and the MetrolistGroup contributors
**License:** GPL-3.0 (unchanged — inherited from Metrolist)
**Package id:** `com.metrolist.music` (left untouched on purpose, see below)

---

## 1. Kya badla (what changed)

Sirf branding badli gayi hai — koi feature add/remove/change nahi kiya gaya.

| File | Change |
|---|---|
| `androidApp/build.gradle.kts` | `manifestPlaceholders["appLabel"]` → `"Octavia"` (release) aur `"Octavia Debug"` (debug). Ye launcher icon ke neeche wala naam hai. |
| `shared/.../composeResources/values/strings.xml` | 88 brand mentions `Metrolist` → `Octavia` (app_name, About screen, notifications, settings, Discord RPC, backup/restore messages, update messages, etc.). License lines ab likhti hain *"Octavia is licensed under GPL-3.0 (fork of Metrolist)"*. Naye strings: `credits_created_by` = **"Created by Raza"**, `credits_upstream` = "Based on Metrolist", `credits_upstream_creator` = "Creator of Metrolist (upstream)". |
| `shared/.../values-*/strings.xml` (57 locale catalogs) | 1,769 user-visible brand mentions `Metrolist` → `Octavia` (Urdu, Hindi, Arabic, Chinese, Spanish, … sab languages). **Translation-provenance comments ko chheda nahi gaya** — attribution intact. |
| `shared/.../ui/screens/AboutScreen.kt` | App ke naam ke neeche **"Created by Raza"** line show hoti hai. |
| `shared/.../ui/screens/AboutContent.kt` | Creator/owner = **Raza** (top "Creator" section). **Mo Agamy** ab "Leads" section me *Creator of Metrolist (upstream)* ke roop me credited hain — naya role `UPSTREAM_CREATOR` add kiya gaya. |
| `gradle.properties` | Sirf **build-machine tuning** (2 CPU / 2 GB RAM sandbox ke liye): `-Xmx3600m`, `workers.max=1`, `parallel=false`, `configuration-cache=false`. App behaviour se koi taluq nahi. |

### Jaan-boojh kar NAHI badla (deliberately untouched)

- **`applicationId = "com.metrolist.music"`** — badalne se widgets, deep links, Shizuku provider, FileProvider authorities, shortcuts aur purane backups/DB migrate karne ka risk tha. "Sab features kaam karein" isliye ye as-is rakha.
  - Note: agar phone pe official Metrolist pehle se installed hai to signature conflict hoga — pehle use uninstall karein.
- **Kotlin package names** (`com.metrolist.*`) — internal, user ko dikhte nahi.
- **`metroproto` submodule** — repo policy: "do not modify".
- **59 locale catalogs ke comments** — Weblate provenance/attribution.
- **Internal action strings** (`com.metrolist.music.action.*`) — ye literals manifest aur code dono jagah consistent hain, badalne se intents toot-te.
- **App icon** — abhi Metrolist ka hi icon hai (naam Octavia). Icon badalna ho to batayein.
- **`appVersion = 14.0.1` / `versionCode = 155`** — upstream release identity.

---

## 2. Legal / license (zaroori)

Metrolist **GPL-3.0** licensed hai. Iska matlab:

1. Ye fork bhi **GPL-3.0** rahega — Octavia ko proprietary/closed-source nahi kiya ja sakta.
2. **Upstream attribution aur copyright notices preserve karna zaroori hai** (isliye About screen me Mo Agamy + upstream repo link + GPL-3.0 license line rakhi gayi hai).
3. Agar aap ye app distribute karein (APK share karein), to **poora source code** bhi available karana hoga — same GPL-3.0 terms pe.
4. "Owner = Raza" ka matlab hai: **is fork ke maintainer/brand owner aap hain**. Original code ka copyright upstream authors ka hi rehta hai — ye legally hataya nahi ja sakta.
5. YouTube/YouTube Music Google ke trademarks hain; app unke naam ka istemaal nahi karti, sirf unke public APIs use karti hai — upstream README ke mutabiq trademarks apne owners ke hain.

> Pichhli Octavia (jo scratch se bani thi, `com.raza.octavia`, Apache-2.0) alag app hai — wo poori tarah aapki own thi. Ye Metrolist fork GPL-3.0 ke daayre me aata hai.

---

## 3. Build kaise karein

Requirements (upstream ke hard requirements):

- **JDK 25.0.5.1+** (root `build.gradle.kts` me `require(...)` hai — JDK 21 fail hota hai)
- Gradle 9.9.2 (wrapper khud download kar leta hai)
- Android SDK: `platforms;android-37.2`, `ndk;30.0.16248370`, build-tools
- Submodules: `git submodule update --init --recursive` (`metroproto` + `libopus`)
- Realistic RAM: 8 GB+ (2 GB box pe 10 GB swap ke saath chalta hai, slow)

```bash
export JAVA_HOME=/path/to/jdk-25
export ANDROID_HOME=/path/to/android-sdk
# release signing (warna release APK unsigned banega):
export KEYSTORE_PATH=keystore/octavia.keystore
export KEYSTORE_PASSWORD=octavia
export KEY_ALIAS=octavia
export KEY_PASSWORD=octavia

./gradlew :androidApp:assembleDebug     # debug APK
./gradlew :androidApp:assembleRelease   # signed release APK (R8 + resource shrink)
```

Output: `androidApp/build/outputs/apk/{debug,release}/`.

**Signing:** `keystore/octavia.keystore` (alias `octavia`, store/key password `octavia`, `CN=Raza, L=Karachi, C=PK`) — publish karne se pehle apna naya keystore bana lein.

---

## 4. Changes ko dobara apply karna

Poora rebrand ek patch file me save hai: `Octavia-rebrand.patch` (repo root se `git diff`).
Naye clone pe apply karne ke liye:

```bash
git clone https://github.com/MetrolistGroup/Metrolist && cd Metrolist
git submodule update --init --recursive
git apply /path/to/Octavia-rebrand.patch
```

---

## 5. Build results (verified in this sandbox, 2026-12-02)

| Build | Result |
|---|---|
| `:androidApp:assembleDebug` | **BUILD SUCCESSFUL in 27m 17s** → `androidApp-debug.apk` 47 MB |
| `:androidApp:assembleRelease` | **BUILD SUCCESSFUL** (R8 + resource shrink) → `androidApp-release.apk` **15.6 MB** |

Release APK verification (`aapt` / `apksigner` / APK contents):

```
package: name='com.metrolist.music'  versionCode='155'  versionName='14.0.1'
sdkVersion: 24   targetSdkVersion: 37   compileSdk: 37
application-label: 'Octavia'
Signer #1 certificate DN: CN=Raza, OU=Octavia, O=Octavia, L=Karachi, ST=Sindh, C=PK
ABIs: arm64-v8a, armeabi-v7a, x86, x86_64   (18 native .so incl. libopusV2JNI.so)
dex: 3 (R8 minified)
```

String resources inside the APK (decoded from `assets/composeResources/.../strings.commonMain.cvr`):

```
app_name                  -> Octavia
credits_created_by        -> Created by Raza
credits_creator           -> Creator of Octavia          (Raza, top "Creator" section)
credits_upstream_creator  -> Creator of Metrolist (upstream)   (Mo Agamy, "Leads" section)
credits_license_desc      -> Octavia is licensed under GPL-3.0 (fork of Metrolist)
credits_upstream          -> Based on Metrolist
```

Sirf 4 strings me "Metrolist" baqi hai — chaaron jaan-boojh kar (GPL attribution).
Urdu / Hindi / Arabic samet **57 locale catalogs** me bhi brand `Octavia` ho gaya
(verified: values-ur 18, values-hi 38, values-ar 18 strings).

Kotlin code, features, database, network layer, widgets, cast/DLNA, Discord RPC,
lyrics, downloads, backup/restore — **sab kuch untouched**. Sirf naam badla hai.

---

## 6. Install kaise karein (Roman Urdu)

1. `Octavia-Metrolist-v14.0.1-release.apk` phone me copy karein.
2. File pe tap karein → "Install anyway / Unknown sources" allow karein.
3. Launcher pe icon ka naam **Octavia** dikhega.
4. App khol kar **Settings → About** pe jaayein: wahan **Octavia**, uske neeche
   **Created by Raza**, aur "Creator" section me **Raza** dikhega.

⚠️ **Zaroori:** package id `com.metrolist.music` wahi hai (features na tootein isliye).
Agar phone pe **official Metrolist** pehle se installed hai, to pehle use **uninstall**
karein — warna "App not installed / signature conflict" error aayega.
(Uninstall se Metrolist ka local data chala jayega; app me Backup & Restore se pehle backup le lein.)

Debug variant (`Octavia-Metrolist-debug.apk`, 47 MB) ka package `com.metrolist.music.debug`
aur label "Octavia Debug" hai — wo release ke saath side-by-side install ho sakta hai.
Debug build slower/hota hai; aam istemaal ke liye **release APK** hi lagayein.

---

## 7. GitHub Actions

Repo me upstream ke CI workflows pehle se maujood hain aur is fork pe bhi kaam karenge:
`.github/workflows/build-android.yml`, `reusable-android-build.yml`, `release.yml`, `nightly.yml`.
Fork karke GitHub pe push karein, phir Actions tab se `build-android` workflow chalayein —
release signing ke liye repo secrets me `KEYSTORE_PATH`/`KEYSTORE_PASSWORD`/`KEY_ALIAS`/`KEY_PASSWORD`
(wala setup) upstream workflow ke mutabiq dein.

---

## 8. v1.1.0 — About / Updates / performance changes

User ki farmaish pe ye tabdeeliyan ki gayi (build: `appVersion=1.1.0`, `versionCode=155`):

**About screen — sirf Raza**
- `AboutContributors.leads` aur `collaborators` → `emptyList()`. "Leads" aur "Collaborators"
  sections ab render hi nahi hote (empty-heading guard `AboutScreen.kt` me laga).
- Creator section me sirf **Raza**, aur naam ke neeche **"Created by Raza"**.
- Upstream **Discord / Telegram / GitHub** community link buttons hata diye
  (`aboutCommunityLinks = emptyList()`).
- License ki line GPL-3.0 ki waja se rakhi gayi (legal requirement), lekin uska link ab
  **aapke repo** pe jaata hai: `https://github.com/gtav527724-sys/octavia-v1.1`
- `SupportPrompt` (doosre developers ke liye donate/sponsor dialog) **poori tarah band**.

**Updates (Settings → Updates)**
- `LATEST_RELEASE_URL` → `api.github.com/repos/gtav527724-sys/octavia-v1.1/releases/latest`
- `AppUpdateManager.RELEASES_URL` (changelog history) → aapka repo
- `NIGHTLY_RELEASE_URL` → aapka repo
- Update cache source badla (`github-releases-octavia-v1`) → upstream ka purana cache khud clear
- Download hone wali update file: `Octavia-<version>.apk`
- Pasandeeda asset naam: `Octavia.apk`, `Octavia-release.apk`, `Octavia-Android-release.apk`,
  `androidApp-release.apk`, `octavia-android-<version>.apk`
- **Share app APK** ab `Octavia-<version>.apk` ke naam se share hota hai
- Discord Rich Presence ka "Visit" button → aapka repo (label "Visit Octavia")
- `appVersion` = `1.1.0` (aapke `v1.1.x` tags ke saath compare ho sake; parser ko `vX.Y.Z` chahiye)

> Publishing ki poori tafseel: **`PUBLISH_GUIDE.md`** (tag format, asset naming, keystore,
> versionCode rules). GitHub Actions workflow: **`.github/workflows/octavia-release.yml`**.

**Performance / anti-lag**
- `artworkBlur` (Android): API 31 se neeche blur skip — wahan Compose blur no-op hai lekin
  graphics layer phir bhi allocate hoti thi.
- Blur radius 24 dp pe clamp — search/library lists me scroll ke dauraan GPU ka bojh kam
  (pehle 56 dp radius per-item lagta tha).
- Release build me R8 minification + resource shrinking + bundled **baseline profile** barqarar
  (jank kam karne ke liye sabse asardaar cheez). Debug APK hamesha release se zyada lag karta hai.

**Baaki (agli build ke liye)**
- Internet Archive (archive.org) support — ArchiveTune jaisa source. Ye ek naya backend +
  search integration hai, isliye alag build cycle me kiya jaayega.

### v1.1.0 build verification (2026-12-03)

```
package: name='com.metrolist.music'  versionCode='155'  versionName='1.1.0'
sdkVersion: 24   targetSdkVersion: 37   application-label: 'Octavia'
Signer #1: CN=Raza, OU=Octavia, O=Octavia, L=Karachi, ST=Sindh, C=PK
native .so: arm64-v8a 5, armeabi-v7a 5, x86 4, x86_64 4 (libopusV2JNI samet)
APK size: 15 MB (R8 minified + resource shrink + baseline profile)
```

APK ke andar se confirm kiya:
- `app_name` → **Octavia**, `settings_about_title` → **About Octavia**, `credits_created_by` → **Created by Raza**
- Updater/asset strings → `gtav527724-sys/octavia-v1.1` (4 jagah), `github-releases-octavia-v1`, `Octavia-release.apk`
- **`Mo Agamy` = 0, `mostafaalagamy` = 0, `discord.com/invite` = 0, `t.me/metrolistapp` = 0** (About se naam aur links gayab)
- `nyxiereal` sirf 3 baar — wo **glyphmind icon library** (third-party dependency) ki apni attribution hai, app UI se taluq nahi

### Agli build me baaki (jaan-boojh kar chhoda, kyunke shared module dobara compile karna padta hai)
- `Settings.kt:712` — `discordButton2Url` ka **stored default** abhi bhi upstream repo hai
  (Discord Rich Presence istemaal karne par dikhta hai)
- `OnboardingContent.kt:333` — privacy policy link `metrolist.cc/privacy` → aapke repo ki `PRIVACY_POLICY.md`
- `ShareUrls.kt` / `YouTubeUrlParsing.kt` — Listen Together ke `metrolist.cc/party|listen` links
  (ye upstream server pe chalti feature hai; domain badalne se feature toot sakta hai)
- Lyrics/AI translation API ke `HTTP-Referer` headers (functional, user ko nahi dikhte)
- **Internet Archive (archive.org) source** — ArchiveTune jaisa feature

---

## 9. v1.1.0 feature build — Internet Archive + naya icon

**Internet Archive (archive.org) source** (ArchiveTune jaisa, lekin native integration):
- Naya backend: `shared/.../api/archive/InternetArchiveClient.kt` — archive.org ke
  `advancedsearch.php` (audio items) aur `metadata/<id>` (playable files) APIs.
- Playback: `shared/.../api/archive/ArchivePlayback.kt` + ek hook
  `DefaultStreamResolver.resolveAttempt()` me — `ia:` prefixed song ids seedha archive.org ki
  download URL se stream hote hain; baaki sab YouTube extraction pe chalta hai jaise pehle.
- Naya screen: **Search tab → niche doosra floating button (library icon) → "Internet Archive"**:
  search → item kholo → tracks list → tap karke play (poora queue `finite` mode me).
- Formats: VBR MP3 / 128k MP3 pehle, phir OGG/M4A/FLAC; ek track ek hi baar dikhta hai
  (FLAC original + MP3 derivative dono hote hain, best format chuna jaata hai); album order barqarar.
- Max 200 tracks per item; length "1595.77" ya "26:36" dono formats parse hote hain.
- Live test (sandbox se): search ✅, metadata ✅, stream URL HEAD 200 + `Accept-Ranges: bytes` ✅.

**Naya Octavia icon + logo**
- Launcher icon ab vector glyph hai: **ring + teen equalizer bars**
  (`androidApp/.../res/drawable/ic_launcher_foreground.xml` + `ic_launcher_monochrome.xml`),
  black background (`@color/ic_launcher_background`) pe white glyph.
- About screen ka logo (`shared/.../composeResources/drawable/logo.png`) bhi usi design ka
  512×512 transparent PNG hai (app usse theme colour me tint karti hai).
- Baaki optional icon themes (aurum, gradient, pride, zenith…) Metrolist ke hi glyphs rakhte hain —
  wo user-selectable packs hain, default icon Octavia ka hai.

**Baaki chhoti safai**
- About ki license line ab sirf: *"Octavia is licensed under GPL-3.0"* (upstream ka zikr UI se hata,
  repo LICENSE + source headers me GPL attribution barqarar — legally zaroori).
- `discordButton2Url` ka default ab aapka repo (Discord RPC "Visit Octavia" button).
- Onboarding ka privacy link ab aapke repo ki `PRIVACY_POLICY.md`.

**Abhi bhi baaki (aage ke cycles)**
- "Reduce motion / performance mode" toggle (settings me)
- Listen Together ke `metrolist.cc` share links (upstream server pe chalti feature hai)
- Lyrics/AI translation ke `HTTP-Referer` headers (functional, UI me nahi dikhte)

---

## 10. v1.1.1 — Performance mode + version bump

**Settings → Appearance → "Performance mode"** (naya switch, default OFF):
- `artworkBlur` (Android) band — MiniPlayer aur search/library lists ka artwork blur
- `queueVerticalBlur` band — lists ke kinare wala gradient blur
- Player ka **liquid/shader artwork background** band (API 33+ RuntimeShader path skip;
  saada artwork backdrop use hota hai) — GPU ka sabse mehnga effect
- Ye teeno `Settings.shared.performanceMode` se gate hote hain (wahi pattern jo `uiEnhancements` use karta hai)

**Version:** `appVersion=1.1.1`, `versionCode=156`
(purani 1.1.0/155 build ke upar update ke roop me install hogi; aapki GitHub release ka tag `v1.1.1` rakhain)

---

## 11. v1.2.0 — FINAL: Melogist rebrand, creator photo, CPO, icon, link cleanup, smooth-mode

**Naam:** app label + sab user-visible strings ab **Melogist** (88 strings), package id `com.metrolist.music`
jabi tak Play listing chahiye wahi rahega (identity), lekin user ko har jagah Melogist dikhta hai.
Version `1.2.0` / code `157`.

**About screen**
- Creator (Raza) ka avatar ab **local photo** hai (`composeResources/drawable/creator_avatar.png`) —
  ui-avatars.com ka external link hata diya.
- Creator ke neeche naya row: **Rauf Mahar — CPO** (`cpo_avatar.png`, local).
- Logo (`logo.png`) ab Melogist mark: navy rounded square + coral wave.

**Icon**
- Naya launcher icon attached design se: navy background + coral wave foreground,
  monochrome (themed icon) white wave; pre-26 layer-list fallback bhi isi set se.
- Settings se **app-icon changer poori tarah hataya** (chooser row + manifest ke 19 extra
  activity-alias); sirf ek original icon bacha hai.

**Link cleanup**
- Listen Together (upstream `metrolist.cc` / `metroserverx.meowery.eu` server) default **OFF**
  aur UI se hidden (manager initialize hi nahi hota jab tak user khud enable na kare) —
  kisi aur ka server/link app me kahin nahi khulta.
- AI lyrics/translation ke `HTTP-Referer` headers ab aapke repo par point karte hain.
- Discord RPC button label "Visit Melogist".
- Baaki sab URLs functional service endpoints hain (YouTube, Last.fm, LRCLIB, archive.org,
  OpenRouter wagera) — ye features hain, UI link nahi.

**Smoothness / 60 fps**
- Pehli launch par device RAM < ~6 GB ho to **performance mode khud ON** ho jaata hai
  (`performanceModeAutoApplied` one-shot flag) — blur + liquid shader OFF = default experience smooth.
- Artwork blur radius clamp 24 dp → **16 dp** (RenderEffect sasta).
- Performance mode switch Settings → Appearance me manual control ke liye maujood hai.

**Play Store ke liye**
- `bundleRelease` (AAB) bhi build hota hai — Play Console par **AAB upload karein** (APK nahi),
  warna Play "upload" error deta hai.
- APK v1+v2+v3 signed + zipaligned hai; sideload par Play Protect ki warning kisi bhi
  naye developer ke APK par aati hai — Play Store se install hone ke baad wo warning nahi aayegi.

---

## 12. v1.2.1 — Play Protect safe update flow + wider creator photo

**Play Protect / Play policy fix**
- `UPDATE_PACKAGES_WITHOUT_USER_ACTION` permission **hataya** (silent-install signal).
- Naya gate: `Settings.updatesInAppInstall` (default **OFF**):
  - OFF = update milne par button **"Open release page"** → release page browser me khulti hai
    (koi in-app APK download/install nahi = dropper-jaisa behavior zero).
  - ON (user opt-in, sideload lovers) = purana in-app download+install flow (root/Shizuku/system).
  - `AppUpdateManager.download()/install()` me early-return gate bhi hai, sirf UI nahi.
- Updates screen par install-method aur auto-install rows sirf gate ON hone par dikhti hain.
- Network config pehle se cleartext-off hai (sab https) — scan me clean signal.
- Asal hal: app **Play Store par publish** hote hi Play Protect package+cert ko recognize karta
  hai; Store/internal-testing se install par koi warning nahi aati. Ye code-side fixes sideload
  scan ke triggers bhi hatate hain.

**Creator photo:** avatar crop ab poori photo-width dikhaata hai (side cropping khatam).

**Version:** 1.2.1 / code 158.
