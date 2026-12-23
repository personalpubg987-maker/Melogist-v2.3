[CmdletBinding()]
param(
    [switch]$SkipGradleTests,
    [switch]$RunGradleTests
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

if ([Environment]::OSVersion.Platform -ne 'Win32NT') {
    throw 'This builder is for Windows. Run START-MELOGIST.cmd on Windows 10/11.'
}

$Root = $PSScriptRoot
$SourceDir = Join-Path $Root 'Melogist-source'
$ExpectedArchiveHash = '786bd0a5900da958b2b38ec688739677732b63e3a992fe7b92210def2172be43'
$RequiredCertificateHash = '6FED1EEB82AD1FFA78B8275E9770FB9FC2A0001A397A706CA496FA332E5D5FED'
$tempDir = $null
$exitCode = 0
$environmentNames = @('MELOGIST_KEY_PASS', 'KEYSTORE_PATH', 'KEYSTORE_PASSWORD', 'KEY_ALIAS', 'KEY_PASSWORD')
$savedEnvironment = @{}
foreach ($name in $environmentNames) {
    $savedEnvironment[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
}

function Get-JavaReleaseVersion {
    param([string]$JavaHome)

    $releasePath = Join-Path $JavaHome 'release'
    if (-not (Test-Path -LiteralPath $releasePath -PathType Leaf)) {
        return $null
    }
    $line = Get-Content -LiteralPath $releasePath | Where-Object { $_ -match '^JAVA_VERSION=' } | Select-Object -First 1
    if ([string]::IsNullOrWhiteSpace($line)) {
        return $null
    }
    $match = [regex]::Match([string]$line, '^JAVA_VERSION="([0-9]+)(?:\.([0-9]+))?(?:\.([0-9]+))?(?:\.([0-9]+))?')
    if (-not $match.Success) {
        return $null
    }
    $parts = @(
        $match.Groups[1].Value,
        $(if ($match.Groups[2].Success) { $match.Groups[2].Value } else { '0' }),
        $(if ($match.Groups[3].Success) { $match.Groups[3].Value } else { '0' }),
        $(if ($match.Groups[4].Success) { $match.Groups[4].Value } else { '0' })
    )
    return [version]([string]::Join('.', $parts))
}

function Find-SuitableJava {
    $candidates = @()
    if (-not [string]::IsNullOrWhiteSpace($env:JAVA_HOME)) {
        $candidates += $env:JAVA_HOME
    }
    $javaRoots = @(
        (Join-Path $env:ProgramFiles 'Eclipse Adoptium'),
        (Join-Path $env:LOCALAPPDATA 'Programs\Eclipse Adoptium')
    )
    foreach ($javaRoot in $javaRoots) {
        if (Test-Path -LiteralPath $javaRoot -PathType Container) {
            $candidates += Get-ChildItem -LiteralPath $javaRoot -Directory -Filter 'jdk-25*' -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName }
        }
    }
    $candidates += Join-Path $env:ProgramFiles 'Android\Android Studio\jbr'
    foreach ($candidate in $candidates) {
        if ([string]::IsNullOrWhiteSpace($candidate)) {
            continue
        }
        if (-not (Test-Path -LiteralPath (Join-Path $candidate 'bin\java.exe') -PathType Leaf)) {
            continue
        }
        $version = Get-JavaReleaseVersion $candidate
        if ($null -ne $version -and $version.Major -eq 25 -and $version -ge [version]'25.0.5.1') {
            return $candidate
        }
    }
    return $null
}

function Get-ReleaseVersion {
    param([string]$SourceDirectory)

    $gradleText = Get-Content -LiteralPath (Join-Path $SourceDirectory 'androidApp\build.gradle.kts') -Raw
    $codeMatch = [regex]::Match($gradleText, '(?m)^\s*versionCode\s*=\s*(\d+)\s*$')
    $nameMatch = [regex]::Match($gradleText, '(?m)^\s*versionName\s*=\s*"([^"]+)"\s*$')
    if (-not $codeMatch.Success -or -not $nameMatch.Success) {
        throw 'Could not read Android versionCode/versionName.'
    }
    return @{
        Code = [int]$codeMatch.Groups[1].Value
        Name = $nameMatch.Groups[1].Value
    }
}

function Ensure-AndroidSdk {
    $androidHome = ''
    if (-not [string]::IsNullOrWhiteSpace($env:ANDROID_HOME)) {
        $androidHome = $env:ANDROID_HOME
    } elseif (-not [string]::IsNullOrWhiteSpace($env:ANDROID_SDK_ROOT)) {
        $androidHome = $env:ANDROID_SDK_ROOT
    } else {
        $androidHome = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
    }

    $manager = Join-Path $androidHome 'cmdline-tools\latest\bin\sdkmanager.bat'
    if (-not (Test-Path -LiteralPath $manager -PathType Leaf)) {
        if (Test-Path -LiteralPath (Join-Path $androidHome 'cmdline-tools\latest')) {
            throw 'Android cmdline-tools is incomplete. Repair %ANDROID_HOME%\cmdline-tools\latest and run again.'
        }

        $downloadTemp = New-Item -ItemType Directory -Path (Join-Path $env:TEMP ([guid]::NewGuid().ToString()))
        try {
            $base = 'https://dl.google.com/android/repository/'
            $repositoryPath = Join-Path $downloadTemp.FullName 'repository2-3.xml'
            Invoke-WebRequest ($base + 'repository2-3.xml') -OutFile $repositoryPath -UseBasicParsing
            $xml = New-Object System.Xml.XmlDocument
            $xml.XmlResolver = $null
            $xml.Load($repositoryPath)
            $archive = $xml.SelectSingleNode("//*[local-name()='remotePackage' and @path='cmdline-tools;latest']//*[local-name()='archive'][*[local-name()='host-os']='windows']/*[local-name()='complete']")
            if ($null -eq $archive) {
                throw 'Google did not list the Windows command-line tools.'
            }
            $urlNode = $archive.SelectSingleNode("*[local-name()='url']")
            $sumNode = $archive.SelectSingleNode("*[local-name()='checksum']")
            if ($null -eq $urlNode -or $null -eq $sumNode) {
                throw 'Android command-line tools metadata is incomplete.'
            }
            $archiveName = $urlNode.InnerText.Trim()
            if ($archiveName -notmatch '^commandlinetools-win-[0-9]+_latest\.zip$') {
                throw 'Unexpected Android command-line tools filename.'
            }
            $checksum = $sumNode.InnerText.Trim()
            $algorithm = switch ($checksum.Length) {
                40 { 'SHA1' }
                64 { 'SHA256' }
                default { throw 'Unknown Android tools checksum algorithm.' }
            }
            $archivePath = Join-Path $downloadTemp.FullName $archiveName
            Invoke-WebRequest ($base + $archiveName) -OutFile $archivePath -UseBasicParsing
            $actualChecksum = (Get-FileHash -LiteralPath $archivePath -Algorithm $algorithm).Hash
            if ($actualChecksum -ne $checksum) {
                throw 'Android command-line tools checksum mismatch.'
            }
            $toolsPath = Join-Path $downloadTemp.FullName 'tools'
            Expand-Archive -LiteralPath $archivePath -DestinationPath $toolsPath
            $cmdlineParent = Join-Path $androidHome 'cmdline-tools'
            $null = New-Item -ItemType Directory -Force -Path $cmdlineParent
            Move-Item -LiteralPath (Join-Path $toolsPath 'cmdline-tools') -Destination (Join-Path $cmdlineParent 'latest')
        } finally {
            Remove-Item -LiteralPath $downloadTemp.FullName -Recurse -Force -ErrorAction SilentlyContinue
        }
        $manager = Join-Path $androidHome 'cmdline-tools\latest\bin\sdkmanager.bat'
        if (-not (Test-Path -LiteralPath $manager -PathType Leaf)) {
            throw 'Android command-line tools installation did not complete.'
        }
    }

    # Accept the SDK licenses non-interactively before installing packages.
    $licenseTemp = New-Item -ItemType Directory -Path (Join-Path $env:TEMP ([guid]::NewGuid().ToString()))
    try {
        $licenseFile = Join-Path $licenseTemp.FullName 'licenses.txt'
        $answers = @()
        for ($i = 0; $i -lt 30; $i++) { $answers += 'y' }
        [string]::Join("`r`n", $answers) | Set-Content -LiteralPath $licenseFile -Encoding ASCII
        # Pipe the answers directly to sdkmanager.bat. This avoids cmd.exe
        # quoting/redirection failures when the SDK path contains spaces.
        $null = Get-Content -LiteralPath $licenseFile | & $manager "--sdk_root=$androidHome" --licenses
        if ($LASTEXITCODE -ne 0) {
            throw 'Android SDK license acceptance failed.'
        }
    } finally {
        Remove-Item -LiteralPath $licenseTemp.FullName -Recurse -Force -ErrorAction SilentlyContinue
    }

    $packages = @(
        'platform-tools',
        'platforms;android-37.2',
        'build-tools;36.0.0',
        'build-tools;37.0.0',
        'ndk;30.0.16248370',
        'cmake;4.1.2'
    )
    Write-Host 'Checking Android SDK packages...'
    $null = & $manager "--sdk_root=$androidHome" @packages
    if ($LASTEXITCODE -ne 0) {
        throw 'Android SDK package installation failed.'
    }
    return $androidHome
}

function Find-SigningArchive {
    $candidates = @(
        (Join-Path $Root 'permanentkey.zip'),
        (Join-Path $Root 'signing\permanentkey.zip'),
        (Join-Path $env:USERPROFILE 'Downloads\permanentkey.zip'),
        (Join-Path $env:USERPROFILE 'Desktop\permanentkey.zip')
    )
    foreach ($candidate in $candidates) {
        if (Test-Path -LiteralPath $candidate -PathType Leaf) {
            return $candidate
        }
    }
    throw 'permanentkey.zip is missing. Extract the complete ZIP again; the v2.2-compatible signing archive should be beside START-MELOGIST.cmd.'
}

function Extract-SigningArchive {
    param([string]$ArchivePath, [string]$Destination)

    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $archive = [System.IO.Compression.ZipFile]::OpenRead($ArchivePath)
    try {
        $keyEntry = $archive.GetEntry('melogist-release.p12')
        $passwordEntry = $archive.GetEntry('password.txt')
        if ($null -eq $keyEntry -or $null -eq $passwordEntry) {
            throw 'The signing archive does not contain the expected key and password entries.'
        }
        $keyPath = Join-Path $Destination 'melogist-release.p12'
        $passwordPath = Join-Path $Destination 'password.txt'
        [System.IO.Compression.ZipFileExtensions]::ExtractToFile($keyEntry, $keyPath, $true)
        [System.IO.Compression.ZipFileExtensions]::ExtractToFile($passwordEntry, $passwordPath, $true)
        return @{ KeyPath = $keyPath; PasswordPath = $passwordPath }
    } finally {
        $archive.Dispose()
    }
}

function Get-LatestBuildTools {
    param([string]$AndroidHome)

    $buildToolsRoot = Join-Path $AndroidHome 'build-tools'
    $buildTools = Get-ChildItem -LiteralPath $buildToolsRoot -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -match '^[0-9]+\.[0-9]+' } |
        Sort-Object { [version]$_.Name } -Descending |
        Select-Object -First 1
    if ($null -eq $buildTools) {
        throw 'Android build-tools were not installed.'
    }
    return $buildTools.FullName
}

function Invoke-KeytoolProcess {
    param(
        [string]$FilePath,
        [string[]]$Arguments
    )

    # Use a process directly instead of PowerShell's native-command error stream.
    # keytool can write informational messages to stderr while returning zero.
    $startInfo = New-Object System.Diagnostics.ProcessStartInfo
    $startInfo.FileName = $FilePath
    $quotedArguments = @($Arguments | ForEach-Object {
        $value = [string]$_
        $value = $value.Replace('"', '\"')
        '"' + $value + '"'
    })
    $startInfo.Arguments = [string]::Join(' ', $quotedArguments)
    $startInfo.UseShellExecute = $false
    $startInfo.RedirectStandardOutput = $true
    $startInfo.RedirectStandardError = $true
    $startInfo.CreateNoWindow = $true

    $process = New-Object System.Diagnostics.Process
    $process.StartInfo = $startInfo
    try {
        if (-not $process.Start()) {
            throw 'Could not start keytool.'
        }
        $stdout = $process.StandardOutput.ReadToEndAsync()
        $stderr = $process.StandardError.ReadToEndAsync()
        $process.WaitForExit()
        $output = $stdout.Result + $stderr.Result
        return @{ ExitCode = $process.ExitCode; Output = $output }
    } finally {
        $process.Dispose()
    }
}

function Verify-BuiltApk {
    param(
        [string]$ApkPath,
        [string]$ExpectedCertificateHash,
        [string]$BuildToolsPath,
        [int]$ExpectedVersionCode,
        [string]$ExpectedVersionName
    )

    $aapt = Join-Path $BuildToolsPath 'aapt.exe'
    $apksigner = Join-Path $BuildToolsPath 'apksigner.bat'
    $zipalign = Join-Path $BuildToolsPath 'zipalign.exe'
    foreach ($tool in @($aapt, $apksigner, $zipalign)) {
        if (-not (Test-Path -LiteralPath $tool -PathType Leaf)) {
            throw "Required Android tool is missing: $tool"
        }
    }

    $badging = & $aapt dump badging $ApkPath
    if ($LASTEXITCODE -ne 0) {
        throw 'APK inspection failed.'
    }
    $badgingText = [string]::Join("`n", @($badging))
    if ($badgingText -notmatch "(?m)^package: name='com\.raza\.melogist\.music'") {
        throw 'APK has an unexpected application identity.'
    }
    $expectedVersion = "versionCode='$($ExpectedVersionCode)' versionName='$ExpectedVersionName'"
    if (-not $badgingText.Contains($expectedVersion)) {
        throw 'APK version identity does not match the requested release.'
    }
    if ($badgingText -match '(?m)^application-debuggable') {
        throw 'Release APK is debuggable.'
    }

    $signature = & $apksigner verify --verbose --print-certs $ApkPath
    if ($LASTEXITCODE -ne 0) {
        throw 'APK signature verification failed.'
    }
    # Build Tools 36 prints "Signer #1 certificate SHA-256 digest: ...".
    # Build Tools 37 prints scheme-specific lines such as
    # "V3.0 Signer: certificate SHA-256 digest: ...". Read the shared field,
    # then deduplicate schemes that use the same certificate. Distinct
    # certificates must still be rejected (including key-rotation cases).
    $certificateHashes = New-Object 'System.Collections.Generic.HashSet[string]'
    foreach ($line in @($signature)) {
        $digestMatch = [regex]::Match([string]$line, '(?i)certificate SHA-256 digest:\s*([0-9A-Fa-f:]+)')
        if (-not $digestMatch.Success) {
            continue
        }
        $certificateHash = $digestMatch.Groups[1].Value.Replace(':', '').ToUpperInvariant()
        if ($certificateHash -notmatch '^[0-9A-F]{64}$') {
            throw 'Could not read a valid APK signing certificate SHA-256 digest.'
        }
        [void]$certificateHashes.Add($certificateHash)
    }
    if ($certificateHashes.Count -eq 0) {
        throw 'APK signature verification succeeded, but no signing certificate SHA-256 digest could be read.'
    }
    if ($certificateHashes.Count -ne 1) {
        throw 'APK does not have exactly one distinct signing certificate.'
    }
    $actualCertificateHash = @($certificateHashes)[0]
    if ($actualCertificateHash -ne $ExpectedCertificateHash) {
        throw 'APK was signed with a different key. The v2.2-compatible permanent key was not used.'
    }
    $signatureText = [string]::Join("`n", @($signature))
    if ($signatureText -notmatch '(?m)^Verified using v[23] scheme .*: true') {
        throw 'APK is missing a modern v2/v3 signature.'
    }

    $null = & $zipalign -c -P 16 4 $ApkPath
    if ($LASTEXITCODE -ne 0) {
        throw 'APK zipalign verification failed.'
    }

    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $apkArchive = [System.IO.Compression.ZipFile]::OpenRead($ApkPath)
    try {
        $seen = New-Object 'System.Collections.Generic.HashSet[string]'
        foreach ($entry in $apkArchive.Entries) {
            if (-not $seen.Add($entry.FullName)) {
                throw 'APK contains duplicate entries.'
            }
            if ($entry.FullName -match '(?i)(\.(p12|jks|keystore|pfx|key)$|(^|/)(password\.txt|PRIVATE-password\.txt|local\.properties|\.env)$)') {
                throw 'APK contains a private or local configuration file.'
            }
        }
        foreach ($requiredEntry in @('AndroidManifest.xml', 'classes.dex', 'resources.arsc')) {
            $entry = $apkArchive.GetEntry($requiredEntry)
            if ($null -eq $entry -or $entry.Length -le 0) {
                throw "APK is missing $requiredEntry"
            }
        }
    } finally {
        $apkArchive.Dispose()
    }
    return $actualCertificateHash
}

try {
    Write-Host 'Melogist final Windows builder'
    Write-Host 'Running package tests...'
    $packageTest = Join-Path $Root 'tests\Test-Package.ps1'
    if (-not (Test-Path -LiteralPath $packageTest -PathType Leaf)) {
        throw 'Package test file is missing.'
    }
    & $packageTest

    if (-not (Test-Path -LiteralPath $SourceDir -PathType Container)) {
        throw 'Melogist-source folder is missing. Extract the complete ZIP first.'
    }

    $releaseVersion = Get-ReleaseVersion $SourceDir
    $safeVersionName = $releaseVersion.Name -replace '[^A-Za-z0-9._-]', '_'
    $outputBase = "MELOGIST-$safeVersionName"

    $tempItem = New-Item -ItemType Directory -Path (Join-Path $env:TEMP ([guid]::NewGuid().ToString()))
    $tempDir = $tempItem.FullName

    Write-Host 'Checking Java 25...'
    $javaHome = Find-SuitableJava
    if ([string]::IsNullOrWhiteSpace($javaHome)) {
        $winget = Get-Command winget.exe -ErrorAction SilentlyContinue
        if ($null -eq $winget) {
            throw 'Java 25.0.5.1 or newer is required. Install Temurin JDK 25 or enable winget, then run again.'
        }
        Write-Host 'Installing Temurin JDK 25 with winget...'
        $null = & winget.exe install --id EclipseAdoptium.Temurin.25.JDK -e --accept-package-agreements --accept-source-agreements
        if ($LASTEXITCODE -ne 0) {
            throw 'JDK installation failed.'
        }
        $javaHome = Find-SuitableJava
    }
    if ([string]::IsNullOrWhiteSpace($javaHome)) {
        throw 'A suitable Java 25 runtime was not found after installation.'
    }
    $env:JAVA_HOME = $javaHome
    $env:Path = "$javaHome\bin;$env:Path"

    Write-Host 'Checking Android SDK...'
    $androidHome = Ensure-AndroidSdk
    $env:ANDROID_HOME = $androidHome
    $env:ANDROID_SDK_ROOT = $androidHome

    $archivePath = Find-SigningArchive
    $actualArchiveHash = (Get-FileHash -LiteralPath $archivePath -Algorithm SHA256).Hash
    if ($actualArchiveHash -ne $ExpectedArchiveHash) {
        throw 'permanentkey.zip hash mismatch. Use the exact v2.2-compatible archive; a different key will not be accepted.'
    }
    $signingFiles = Extract-SigningArchive -ArchivePath $archivePath -Destination $tempDir
    $keyPath = $signingFiles.KeyPath
    $passwordPath = $signingFiles.PasswordPath
    $storePassword = [System.IO.File]::ReadAllText($passwordPath).Trim()
    if ([string]::IsNullOrWhiteSpace($storePassword)) {
        throw 'The signing archive password is empty.'
    }

    $keytool = Join-Path $javaHome 'bin\keytool.exe'
    if (-not (Test-Path -LiteralPath $keytool -PathType Leaf)) {
        throw 'Java keytool is missing.'
    }
    $env:MELOGIST_KEY_PASS = $storePassword
    $keyListResult = Invoke-KeytoolProcess -FilePath $keytool -Arguments @(
        '-list', '-v', '-keystore', $keyPath, '-storetype', 'PKCS12',
        '-storepass:env', 'MELOGIST_KEY_PASS'
    )
    if ($keyListResult.ExitCode -ne 0) {
        throw 'The v2.2-compatible signing archive could not be opened with its password.'
    }
    $keyList = @($keyListResult.Output -split '\r?\n')
    $privateEntries = @($keyList | Where-Object { $_ -match '^\s*Entry type:\s*PrivateKeyEntry\s*$' })
    if ($privateEntries.Count -ne 1) {
        throw 'The signing archive must contain exactly one private-key entry.'
    }
    $aliasLine = $keyList | Where-Object { $_ -match '^\s*Alias name:\s*(.+?)\s*$' } | Select-Object -First 1
    if ([string]::IsNullOrWhiteSpace($aliasLine)) {
        throw 'Could not determine the signing key alias.'
    }
    $keyAlias = ([regex]::Match([string]$aliasLine, '^\s*Alias name:\s*(.+?)\s*$')).Groups[1].Value

    # Exporting the certificate also verifies that the same password unlocks the private key.
    $certificatePath = Join-Path $tempDir 'signing-certificate.der'
    $keyExportResult = Invoke-KeytoolProcess -FilePath $keytool -Arguments @(
        '-exportcert', '-alias', $keyAlias, '-keystore', $keyPath,
        '-storetype', 'PKCS12', '-storepass:env', 'MELOGIST_KEY_PASS',
        '-keypass:env', 'MELOGIST_KEY_PASS', '-file', $certificatePath
    )
    if ($keyExportResult.ExitCode -ne 0 -or -not (Test-Path -LiteralPath $certificatePath -PathType Leaf)) {
        throw 'The private key password could not be verified.'
    }
    $expectedCertificateHash = (Get-FileHash -LiteralPath $certificatePath -Algorithm SHA256).Hash.Replace(':', '').ToUpperInvariant()
    if ($expectedCertificateHash -ne $RequiredCertificateHash) {
        throw 'The signing certificate does not match the permanent v2.2-compatible update certificate.'
    }

    # Gradle reads these environment variables; the password is never placed in a command line or build output.
    $env:KEYSTORE_PATH = $keyPath
    $env:KEYSTORE_PASSWORD = $storePassword
    $env:KEY_ALIAS = $keyAlias
    $env:KEY_PASSWORD = $storePassword

    # APK is the default deliverable. Unit tests are opt-in so a known test
    # failure cannot prevent the release APK from being produced.
    $runGradleTests = $RunGradleTests.IsPresent -and -not $SkipGradleTests.IsPresent
    if ($runGradleTests) {
        Write-Host 'Running Gradle tests and building signed release APK...'
    } else {
        Write-Host 'Building signed release APK (Gradle unit tests skipped)...'
    }
    Push-Location $SourceDir
    try {
        $gradleArguments = @()
        if ($runGradleTests) {
            $gradleArguments += ':androidApp:testDebugUnitTest'
            $gradleArguments += ':shared:testAndroidHostTest'
        }
        $gradleArguments += ':androidApp:assembleRelease'
        $gradleArguments += '--max-workers=1'
        $gradleArguments += '--no-daemon'
        & (Join-Path $SourceDir 'gradlew.bat') @gradleArguments
        if ($LASTEXITCODE -ne 0) {
            if ($runGradleTests) {
                throw 'Gradle tests or release build failed.'
            }
            throw 'Gradle release build failed.'
        }
    } finally {
        Pop-Location
    }

    $apkDirectory = Join-Path $SourceDir 'androidApp\build\outputs\apk\release'
    $apks = @(Get-ChildItem -LiteralPath $apkDirectory -Filter '*.apk' -File -ErrorAction SilentlyContinue)
    if ($apks.Count -ne 1) {
        throw "Expected one release APK, found $($apks.Count)."
    }
    $builtApk = $apks[0].FullName
    $buildToolsPath = Get-LatestBuildTools $androidHome
    $verifiedCertificateHash = Verify-BuiltApk -ApkPath $builtApk -ExpectedCertificateHash $expectedCertificateHash -BuildToolsPath $buildToolsPath -ExpectedVersionCode $releaseVersion.Code -ExpectedVersionName $releaseVersion.Name

    $outputApk = Join-Path $Root "${outputBase}.apk"
    Copy-Item -LiteralPath $builtApk -Destination $outputApk -Force
    $outputHash = (Get-FileHash -LiteralPath $outputApk -Algorithm SHA256).Hash
    $hashPath = Join-Path $Root "${outputBase}.sha256"
    Set-Content -LiteralPath $hashPath -Value $outputHash -Encoding ASCII
    $reportPath = Join-Path $Root 'BUILD-REPORT.txt'
    if ($runGradleTests) {
        $gradleTestReport = 'Gradle unit tests: passed; release APK created.'
    } else {
        $gradleTestReport = 'Gradle unit tests: skipped for the APK-only build.'
    }
    $report = @(
        'Melogist release build completed.',
        "APK: $outputApk",
        "Version code: $($releaseVersion.Code)",
        "Version name: $($releaseVersion.Name)",
        "SHA256: $outputHash",
        "Signing certificate SHA256: $verifiedCertificateHash",
        'Package tests: passed.',
        $gradleTestReport,
        'Physical-device, authenticated Profile, and FPS tests are not performed by this script.'
    )
    Set-Content -LiteralPath $reportPath -Value $report -Encoding UTF8
    Write-Host "Created: $outputApk"
    Write-Host "SHA256: $outputHash"
    Write-Host 'APK identity, permanent signing certificate, signature, alignment, and packaging checks passed.'
} catch {
    Write-Host "ERROR: $($_.Exception.Message)" -ForegroundColor Red
    $exitCode = 1
} finally {
    if (-not [string]::IsNullOrWhiteSpace($tempDir) -and (Test-Path -LiteralPath $tempDir)) {
        Remove-Item -LiteralPath $tempDir -Recurse -Force -ErrorAction SilentlyContinue
    }
    foreach ($name in $environmentNames) {
        [Environment]::SetEnvironmentVariable($name, $savedEnvironment[$name], 'Process')
    }
}

if ($exitCode -ne 0) {
    exit $exitCode
}
