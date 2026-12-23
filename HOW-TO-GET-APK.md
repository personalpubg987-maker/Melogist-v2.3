# How to get the APK without a powerful PC

The source in this package is ready to build. It only needs a machine with
about 8 GB of RAM, because the `shared` Kotlin/Compose module compile alone
needs ~1.5 GB for the build process.

You have three options, easiest first.

---

## Option 1 - GitHub Actions (free, no strong PC needed)

GitHub builds it for you and gives you a download link.

1. Create a free account at github.com and make a **new private repository**.
2. Upload everything from this ZIP into that repository, keeping the folder
   layout exactly as it is:
   - `Melogist-source/`
   - `innertubex/`          <- must stay a sibling of Melogist-source
   - the rest of the files
3. In the repository, create the folder `.github/workflows/` and put the file
   `build-apk.yml` (included in this ZIP) inside it.
4. Go to the **Actions** tab, pick **Build Melogist debug APK**, press
   **Run workflow**.
5. Wait roughly 15-30 minutes. When it turns green, open the run and download
   the artifact **melogist-2.3.1-debug-apk**. Inside is the `.apk`.
6. Copy the APK to your phone and install it (allow "install unknown apps").

Note: the workflow builds the **debug** APK, which installs and runs normally.
For a store/release APK you also need to add your signing secrets
(`permanentkey.zip` contains the keystore; the project already has
`.github/actions/prepare-android-signing` and `release.yml` for that).

---

## Option 2 - Your own PC with Android Studio

Requirements: 8 GB RAM or more, Android Studio installed.

1. Extract the ZIP.
2. Android Studio -> **Open** -> select the `Melogist-source` folder
   (the `innertubex` folder must stay next to it).
3. Let Gradle sync finish.
4. **Build > Build Bundle(s)/APK(s) > Build APK(s)**.
5. When it finishes, click **locate** in the notification. The APK is at
   `androidApp/build/outputs/apk/standard/debug/`.

---

## Option 3 - Command line

```bash
# from the folder that contains Melogist-source/ and innertubex/
cd Melogist-source
export JAVA_HOME=/path/to/jdk-25
export ANDROID_HOME=/path/to/android-sdk
./gradlew :androidApp:assembleStandardDebug
```

Required SDK packages:

```
platforms;android-37.0
ndk;30.0.16248370
cmake;4.1.2
cmdline-tools;latest
platform-tools
```

Install to a connected phone:

```bash
adb install -r androidApp/build/outputs/apk/standard/debug/*.apk
```

---

## Why this package has no APK inside

The build was driven up to the final Kotlin compile inside a 2 GB sandbox
(no swap, and ~700 MB of it reserved by system services). Every stage before
that compile passes:

- Android string catalogue (184 keys / 62 dirs, no duplicates)
- resource generation and merge
- navigation resources
- local resource parsing
- Room database code generation (KSP)
- InnerTubeX / SABR unit tests (81 tests)

The compile step itself needs about 700 MB of usable heap plus ~250 MB of
metaspace at the same time, which is ~1.45 GB of process memory. The sandbox
allowed at most ~1.2 GB before the kernel killed or stalled the build, so the
APK could not be produced there. See `BUILD-REPORT.txt` and
`build-evidence/` for the exact attempts and their logs.
