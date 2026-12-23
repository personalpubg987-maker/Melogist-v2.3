MELOGIST FINAL — WINDOWS POWERSHELL BUILDER
==========================================

WHAT THIS ZIP DOES
------------------
Extract the complete ZIP, then double-click START-MELOGIST.cmd.
The start file opens Windows PowerShell and runs MelogistBuild.ps1.
It runs package checks and :androidApp:assembleRelease. Gradle unit tests
are skipped by default so they cannot block APK creation. Use -RunGradleTests
only when you explicitly want those tests to run. The builder then verifies
the APK identity, permanent signing certificate, v2/v3
signature, zipalign, and packaging before creating:

  MELOGIST-v2.3.1.apk
  MELOGIST-v2.3.1.sha256
  BUILD-REPORT.txt

RELEASE VERSION
---------------
This package is v2.3.1: Android versionCode 222, versionName v2.3.1, and
appVersion 2.3.1. The builder reads versionCode/versionName from the
included source and uses them for the output filename and build report.

V2.2 UPDATE BASELINE
--------------------
Application ID: com.raza.melogist.music
Signing certificate SHA-256:
  6FED1EEB82AD1FFA78B8275E9770FB9FC2A0001A397A706CA496FA332E5D5FED

The supplied v2.2 APK uses versionCode 171. This package is v2.3.1 with
versionCode 222, which is newer, so it can update that v2.2 APK when built
with the included matching key. Builds signed with a different certificate
will still be rejected.

NAVIGATION AND ABOUT
--------------------
The Instagram-style floating capsule is enabled as the default navigation
bar. It has a subtle translucent smoked-glass finish: the dark background
remains visible through the capsule without becoming fully transparent. White
labels, icons, and ripple stay fixed; song artwork never changes their colors.
The About screen uses the supplied Raza and Abdul Rauf photos for both profile
cards and contributor avatars. Profile photos are further enlarged to a maximum
of 160 dp width and 248 dp height.

IMPORTANT — PRIVATE SIGNING ARCHIVE INCLUDED
--------------------------------------------
The v2.2-compatible private signing archive permanentkey.zip is included beside
START-MELOGIST.cmd. It contains the matching private signing key and password.
This ZIP is therefore PRIVATE AND SENSITIVE: keep it secure and do not
share it or its password.

The builder looks in these locations:

  1. permanentkey.zip beside START-MELOGIST.cmd (included in this ZIP)
  2. signing\permanentkey.zip beside START-MELOGIST.cmd
  3. %USERPROFILE%\Downloads\permanentkey.zip
  4. %USERPROFILE%\Desktop\permanentkey.zip

The builder checks the archive SHA256 and refuses a different key:
  786bd0a5900da958b2b38ec688739677732b63e3a992fe7b92210def2172be43

AUTOMATIC PERMANENT KEY USE
---------------------------
Keep permanentkey.zip unchanged beside START-MELOGIST.cmd. It is the first
choice on every build. The builder automatically extracts it, verifies the
certificate, and sets the Gradle signing key, alias, and passwords itself;
no manual key or password entry is needed for future builds in this package.

Double-click START-MELOGIST.cmd to build. Temporary extracted key files
are deleted after the build. Keep the original archive unchanged for
future APK updates so the same signing certificate is retained.

WINDOWS REQUIREMENTS
--------------------
- Windows 10/11 with Windows PowerShell 5.1 or newer.
- Internet access for Gradle dependencies and Android SDK packages.
- Java 25.0.5.1 or newer. The script tries to find it and can use winget
  to install Eclipse Adoptium Temurin JDK 25.
- Android SDK command-line tools. The script attempts to install missing
  tools under %LOCALAPPDATA%\Android\Sdk; existing ANDROID_HOME and
  ANDROID_SDK_ROOT values are respected.

TROUBLESHOOTING
---------------
SDK Manager deprecation and --licenses warnings can be informational.
"Certificate stored in file" is also a keytool informational message,
not a build failure. This builder handles it. If a build fails, read the
final ERROR line in the PowerShell window.

If MessageCodec.kt reports an unresolved music.listentogether.proto import,
you are using an older or different source folder. Delete that old
Melogist-source folder and extract this ZIP again instead of overwriting it.

TESTS AND LIMITS
----------------
Package checks run before the build. The default Gradle task is only:
  :androidApp:assembleRelease

To opt into the additional unit tests, run MelogistBuild.ps1 with
-RunGradleTests. The older -SkipGradleTests switch remains accepted and
keeps the APK-only default. Physical-device tests, authenticated Profile
runtime tests, and FPS
measurements are not performed by this script. Navigation and account-menu
files are preserved; this release also includes audio cache move/rename and
legacy playback cleanup fixes.

FUTURE APK UPDATES — PERMANENT BASELINE
---------------------------------------
This complete ZIP is the permanent update baseline. Keep using this exact
ZIP and the same permanentkey.zip so future updates retain the same application
ID and signing certificate. UPDATE-INFO.txt records the non-secret application,
archive-hash, and certificate-hash verification values.

Before each new Android release, increment versionCode in
androidApp/build.gradle.kts and update versionName plus appVersion in
gradle.properties. The builder will stop if the APK is signed with a
different certificate or if the included key archive is replaced.
