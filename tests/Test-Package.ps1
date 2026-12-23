$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $PSScriptRoot
$SourceDir = Join-Path $Root 'Melogist-source'

function Join-TestPath {
    param([string]$Base, [string]$Relative)
    $separator = [string][IO.Path]::DirectorySeparatorChar
    return Join-Path $Base ($Relative.Replace('/', $separator))
}

$requiredFiles = @(
    'START-MELOGIST.cmd',
    'MelogistBuild.ps1',
    'UPDATE-INFO.txt',
    'permanentkey.zip',
    'Melogist-source/gradlew.bat',
    'Melogist-source/gradle/wrapper/gradle-wrapper.jar',
    'Melogist-source/androidApp/build.gradle.kts',
    'Melogist-source/shared/build.gradle.kts',
    'Melogist-source/metroproto/listentogether.proto',
    'Melogist-source/opusDecoder/src/main/jni/CMakeLists.txt',
    'Melogist-source/shared/src/jvmSharedMain/kotlin/com/raza/melogist/listentogether/codec/MessageCodec.kt',
    'Melogist-source/androidApp/src/main/kotlin/com/raza/melogist/android/ui/Navigation.kt',
    'Melogist-source/androidApp/src/main/kotlin/com/raza/melogist/android/ui/MetrolistApp.kt',
    'Melogist-source/androidApp/src/main/kotlin/com/raza/melogist/android/ui/MetrolistScaffold.kt',
    'Melogist-source/androidApp/src/main/kotlin/com/raza/melogist/android/ui/components/DynamicCapsuleNavBar.kt',
    'Melogist-source/androidApp/src/main/kotlin/com/raza/melogist/android/ui/components/DynamicNavTabItem.kt',
    'Melogist-source/shared/src/commonMain/composeResources/drawable/raza_profile_photo.jpg',
    'Melogist-source/shared/src/commonMain/composeResources/drawable/partner_profile_photo.jpg',
    'Melogist-source/shared/src/commonMain/composeResources/drawable/creator_avatar.png',
    'Melogist-source/shared/src/commonMain/composeResources/drawable/cpo_avatar.png'
)
foreach ($relativePath in $requiredFiles) {
    if (-not (Test-Path -LiteralPath (Join-TestPath $Root $relativePath) -PathType Leaf)) {
        throw "Required package file is missing: $relativePath"
    }
}

# Verify the included private archive structurally without displaying its contents.
Add-Type -AssemblyName System.IO.Compression.FileSystem
$signingArchivePath = Join-TestPath $Root 'permanentkey.zip'
$signingArchive = [System.IO.Compression.ZipFile]::OpenRead($signingArchivePath)
try {
    if ($null -eq $signingArchive.GetEntry('melogist-release.p12') -or $null -eq $signingArchive.GetEntry('password.txt')) {
        throw 'The included permanentkey.zip is missing its key or password entry.'
    }
} finally {
    $signingArchive.Dispose()
}
$expectedArchiveHash = '786bd0a5900da958b2b38ec688739677732b63e3a992fe7b92210def2172be43'
$actualArchiveHash = (Get-FileHash -LiteralPath $signingArchivePath -Algorithm SHA256).Hash
if ($actualArchiveHash -ne $expectedArchiveHash) {
    throw 'The included signing archive is not the verified v2.2-compatible key archive.'
}

# The source tree must not carry additional signing credentials or local Android configuration.
$forbidden = Get-ChildItem -LiteralPath $SourceDir -Recurse -File -ErrorAction SilentlyContinue |
    Where-Object {
        $_.Name -match '(?i)\.(p12|jks|keystore|pfx|key)$' -or
        $_.Name -in @('password.txt', 'PRIVATE-password.txt', 'local.properties', '.env', 'permanentkey.zip')
    }
if (@($forbidden).Count -ne 0) {
    throw 'Private signing or local configuration files were found in Melogist-source.'
}

$androidGradle = Get-Content -LiteralPath (Join-TestPath $SourceDir 'androidApp/build.gradle.kts') -Raw
if ($androidGradle -notmatch '(?m)^\s*applicationId\s*=\s*"com\.raza\.melogist\.music"\s*$') {
    throw 'Expected the v2.2-compatible application ID com.raza.melogist.music.'
}
foreach ($variableName in @('KEYSTORE_PATH', 'KEYSTORE_PASSWORD', 'KEY_ALIAS', 'KEY_PASSWORD')) {
    if (-not $androidGradle.Contains($variableName)) {
        throw "Gradle signing configuration is missing $variableName."
    }
}

# Final release identity: v2.3.1 / Android build 222.
if ($androidGradle -notmatch '(?m)^\s*versionCode\s*=\s*222\s*$') {
    throw 'Expected Android versionCode 222 for the v2.3.1 release.'
}
if ($androidGradle -notmatch '(?m)^\s*versionName\s*=\s*"v2\.3\.1"\s*$') {
    throw 'Expected Android versionName v2.3.1 for this release.'
}
$gradleProperties = Get-Content -LiteralPath (Join-TestPath $SourceDir 'gradle.properties') -Raw
if ($gradleProperties -notmatch '(?m)^appVersion=2\.3\.1\s*$') {
    throw 'Expected appVersion 2.3.1 for the v2.3.1 release.'
}

# KSP 2.3.14 rejects whitespace in custom command-line argument providers.
$sharedGradle = Get-Content -LiteralPath (Join-TestPath $SourceDir 'shared/build.gradle.kts') -Raw
if (-not $sharedGradle.Contains('arg("room.schemaLocation", roomSchemaDirectory.asFile.absolutePath)')) {
    throw 'Room schema location must use the structured KSP map argument.'
}
if ($sharedGradle.Contains('arg(RoomSchemaArgProvider')) {
    throw 'The whitespace-sensitive RoomSchemaArgProvider must not be used.'
}

# Keep the protobuf Java package and its Kotlin import in sync with the
# v2.2-compatible music application namespace.
$messageCodec = Get-Content -LiteralPath (Join-TestPath $SourceDir 'shared/src/jvmSharedMain/kotlin/com/raza/melogist/listentogether/codec/MessageCodec.kt') -Raw
$listenTogetherProto = Get-Content -LiteralPath (Join-TestPath $SourceDir 'metroproto/listentogether.proto') -Raw
if (-not $messageCodec.Contains('import com.raza.melogist.music.listentogether.proto.Listentogether')) {
    throw 'MessageCodec.kt must import the music.listentogether.proto Listentogether class.'
}
if (-not $listenTogetherProto.Contains('option java_package = "com.raza.melogist.music.listentogether.proto";')) {
    throw 'The Listen Together protobuf Java package does not match MessageCodec.kt.'
}

# Windows file locking and rename behavior must not break cache migration/removal.
$audioCacheManager = Get-Content -LiteralPath (Join-TestPath $SourceDir 'androidApp/src/main/kotlin/com/raza/melogist/android/playback/AudioCacheManager.kt') -Raw
$legacyAudioCache = Get-Content -LiteralPath (Join-TestPath $SourceDir 'androidApp/src/main/kotlin/com/raza/melogist/android/playback/LegacyAudioCache.kt') -Raw
if (-not $audioCacheManager.Contains('LegacyAudioFileLifecycle.deleteManifest')) {
    throw 'Legacy cache removal must use the open-file-aware lifecycle.'
}
if (-not $legacyAudioCache.Contains('deletePendingFilesLocked')) {
    throw 'Legacy audio deferred deletion is missing.'
}
if (-not $audioCacheManager.Contains('if (!preferred.exists())')) {
    throw 'Audio publishing must not pre-create an existing rename target.'
}
if ($audioCacheManager.Contains('preferred.createNewFile()')) {
    throw 'The Windows rename-target pre-creation bug is still present.'
}

# APK creation is the default; unit tests remain available only as an opt-in.
$builder = Get-Content -LiteralPath (Join-TestPath $Root 'MelogistBuild.ps1') -Raw
if (-not $builder.Contains('$runGradleTests = $RunGradleTests.IsPresent -and -not $SkipGradleTests.IsPresent')) {
    throw 'The builder must default to an APK-only build unless tests are explicitly requested.'
}
if (-not $builder.Contains(':androidApp:assembleRelease')) {
    throw 'The builder must include the release APK task.'
}
# AGP exposes debug unit tests here; release has no testReleaseUnitTest task.
if (-not $builder.Contains(':androidApp:testDebugUnitTest')) {
    throw 'The builder must run the Android debug unit-test task.'
}
if ($builder.Contains(':androidApp:testReleaseUnitTest')) {
    throw 'The builder references a nonexistent Android release unit-test task.'
}
if (-not $builder.Contains(':shared:testAndroidHostTest')) {
    throw 'The builder must run the shared Android host-test task.'
}
foreach ($automaticSetting in @('$env:KEYSTORE_PATH = $keyPath', '$env:KEYSTORE_PASSWORD = $storePassword', '$env:KEY_ALIAS = $keyAlias', '$env:KEY_PASSWORD = $storePassword')) {
    if (-not $builder.Contains($automaticSetting)) {
        throw "The builder must automatically configure permanent signing: $automaticSetting"
    }
}

# Preserve the capsule/profile routes that are part of this source package.
$navigation = Get-Content -LiteralPath (Join-TestPath $SourceDir 'androidApp/src/main/kotlin/com/raza/melogist/android/ui/Navigation.kt') -Raw
$app = Get-Content -LiteralPath (Join-TestPath $SourceDir 'androidApp/src/main/kotlin/com/raza/melogist/android/ui/MetrolistApp.kt') -Raw
if (-not $navigation.Contains('onProfileClick: (() -> Unit)? = null')) {
    throw 'Navigation profile callback guard changed.'
}
if (-not $navigation.Contains('onProfileClick?.invoke() ?: navigator.navigate(Screen.Login)')) {
    throw 'Navigation profile Login fallback changed.'
}
if (-not $app.Contains('onProfileClick = { showCapsuleAccountMenu = true }')) {
    throw 'Capsule account-menu callback is missing.'
}

# The capsule is the default, translucent smoked-glass/white navigation bar.
$capsule = Get-Content -LiteralPath (Join-TestPath $SourceDir 'androidApp/src/main/kotlin/com/raza/melogist/android/ui/components/DynamicCapsuleNavBar.kt') -Raw
$tabItem = Get-Content -LiteralPath (Join-TestPath $SourceDir 'androidApp/src/main/kotlin/com/raza/melogist/android/ui/components/DynamicNavTabItem.kt') -Raw
$settings = Get-Content -LiteralPath (Join-TestPath $SourceDir 'shared/src/commonMain/kotlin/com/raza/melogist/shared/settings/Settings.kt') -Raw
if (-not $capsule.Contains('CapsuleGlassBlack') -or -not $capsule.Contains('Brush.verticalGradient') -or -not $capsule.Contains('0xB3000000') -or -not $capsule.Contains('fillMaxWidth(0.88f)')) {
    throw 'The translucent smoked-glass 88% capsule is missing.'
}
if ($capsule.Contains('rememberAnimatedSongThemeState') -or $capsule.Contains('dynamicGlass') -or $capsule.Contains('dynamicAmbientGlow')) {
    throw 'Song-palette drawing must not control the capsule colors.'
}
if (-not $tabItem.Contains('val iconColor = Color.White') -or -not $tabItem.Contains('ripple(color = Color.White)')) {
    throw 'The capsule foreground and ripple must remain white.'
}
if (-not $settings.Contains('preference(FloatingNavBarKey, true)')) {
    throw 'Floating capsule navigation must be enabled by default.'
}

# Permanent update metadata and larger About profile photos are part of the package.
$updateInfo = Get-Content -LiteralPath (Join-TestPath $Root 'UPDATE-INFO.txt') -Raw
$about = Get-Content -LiteralPath (Join-TestPath $SourceDir 'shared/src/commonMain/kotlin/com/raza/melogist/shared/ui/screens/AboutScreen.kt') -Raw
if (-not $updateInfo.Contains('com.raza.melogist.music') -or -not $updateInfo.Contains('6FED1EEB82AD1FFA78B8275E9770FB9FC2A0001A397A706CA496FA332E5D5FED') -or -not $updateInfo.Contains('786bd0a5900da958b2b38ec688739677732b63e3a992fe7b92210def2172be43')) {
    throw 'Permanent v2.2-compatible update identity, certificate, or archive metadata is missing.'
}
if (-not $about.Contains('widthIn(max = 160.dp)') -or -not $about.Contains('heightIn(max = 248.dp)')) {
    throw 'The further enlarged About profile photos are missing.'
}

Write-Host 'Package tests passed: complete source, v2.2-compatible update metadata and signing configuration, smoked-glass capsule, and About photos.'
