# Building Melogist 2.3.1

## Requirements
- JDK 25 (or the JDK pinned by the project toolchain)
- Android SDK with:
  - platforms;android-37.0
  - ndk;30.0.16248370
  - cmake;4.1.2
  - cmdline-tools;latest
  - platform-tools
- At least 8 GB RAM (the Kotlin compile of the `shared` module needs
  ~1.5 GB for the Gradle JVM alone; the build also runs Room KSP
  over the same module)

## Command line

```bash
cd Melogist-source
export JAVA_HOME=/path/to/jdk-25
export ANDROID_HOME=/path/to/android-sdk

./gradlew :androidApp:assembleStandardDebug
```

The APK lands in:

```
androidApp/build/outputs/apk/standard/debug/
```

Install it with:

```bash
adb install -r androidApp/build/outputs/apk/standard/debug/<name>.apk
```

## Android Studio
Open the `Melogist-source` folder, let Gradle sync, then
Build > Build Bundle(s)/APK(s) > Build APK(s).
Select the `standardDebug` variant.

## Low-memory machines
If you must build on a small machine, these settings in
`gradle.properties` were the most successful ones found while
trying to fit this project into 2 GB of RAM:

```properties
org.gradle.jvmargs=-Xmx640m -XX:MaxMetaspaceSize=384m -XX:+UseSerialGC
org.gradle.parallel=false
org.gradle.workers.max=1
kotlin.compiler.execution.strategy=in-process
```

With those, Room KSP completes; the Kotlin compile still needs a
larger heap, so a second pass with `-Xmx1024m` and
`-XX:MaxMetaspaceSize=288m` is required on a machine with more RAM.
On 8 GB or more, just use the project defaults.

## Notes
- This package is source. No APK is included: the APK could not be
  assembled inside the 2 GB build sandbox (see BUILD-REPORT.txt).
- `Melogist-source/` is the audited, corrected tree and is the
  source of truth. The canonical baseline ZIP was left untouched.
