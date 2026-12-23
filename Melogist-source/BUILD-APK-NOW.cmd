@echo off
setlocal enabledelayedexpansion
title Melogist APK Builder
cd /d "%~dp0"

REM ============================================================
REM  Melogist - one click APK builder (Windows)
REM  Put this file in the folder that contains gradlew.bat
REM  (i.e. inside Melogist-source\). Double click it.
REM  Result: APK on your Desktop + full log in build-log.txt
REM ============================================================

set "LOG=%~dp0build-log.txt"
echo ===== Melogist build started %DATE% %TIME% ===== > "%LOG%"

REM ---------- 1. JDK ----------
set "JAVA_OK="
where java >nul 2>nul && (
  for /f "tokens=3" %%v in ('java -version 2^>^&1 ^| findstr /i "version"') do set "JV=%%v"
  echo Found java !JV! >> "%LOG%"
)
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_OK=1"
if not defined JAVA_HOME (
  if exist "%LOCALAPPDATA%\Programs\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=%LOCALAPPDATA%\Programs\Android Studio\jbr"
  if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
  if exist "%ProgramFiles%\Eclipse Adoptium\jdk-21" set "JAVA_HOME=%ProgramFiles%\Eclipse Adoptium\jdk-21"
  if exist "%ProgramFiles%\Java\jdk-21" set "JAVA_HOME=%ProgramFiles%\Java\jdk-21"
)
if exist "%JAVA_HOME%\bin\java.exe" (
  set "JAVA_OK=1"
  echo JAVA_HOME=%JAVA_HOME% >> "%LOG%"
  set "PATH=%JAVA_HOME%\bin;%PATH%"
) else (
  echo.
  echo   [X] Java nahi mila. Android Studio install karein ya JDK 21 install karein.
  echo   [X] Java not found. Install Android Studio or JDK 21.
  echo JAVA NOT FOUND >> "%LOG%"
  pause & exit /b 1
)

REM ---------- 2. Android SDK ----------
if not defined ANDROID_HOME (
  if exist "%LOCALAPPDATA%\Android\Sdk" set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
)
if not defined ANDROID_HOME (
  echo.
  echo   [X] Android SDK nahi mila. Android Studio khol kar SDK install karein.
  echo   [X] Android SDK not found.
  echo SDK NOT FOUND >> "%LOG%"
  pause & exit /b 1
)
echo ANDROID_HOME=%ANDROID_HOME% >> "%LOG%"

REM ---------- 3. Build ----------
echo.
echo   Building debug APK - pehli baar 8-15 minute lag sakte hain...
echo   Building debug APK - first run can take 8-15 minutes...
echo.
call gradlew.bat :androidApp:assembleDebug --console=plain --stacktrace >> "%LOG%" 2>&1
set "RC=%ERRORLEVEL%"

REM ---------- 4. Collect APK ----------
set "APK="
for /r "%~dp0androidApp\build\outputs\apk" %%f in (*.apk) do set "APK=%%f"

if "%RC%"=="0" if defined APK (
  if exist "%USERPROFILE%\Desktop" (
    copy /y "!APK!" "%USERPROFILE%\Desktop\Melogist-debug.apk" >nul
    echo.
    echo   [OK] APK ready:  %USERPROFILE%\Desktop\Melogist-debug.apk
    echo   [OK] APK copied to Desktop
    start "" "%USERPROFILE%\Desktop"
  ) else (
    echo.
    echo   [OK] APK ready:  !APK!
  )
  echo BUILD OK >> "%LOG%"
  pause & exit /b 0
)

echo.
echo   [X] Build fail hua. Log: %LOG%
echo   [X] Build FAILED. Log file: %LOG%
echo.
echo   ---- aakhri 25 lines ----
powershell -NoProfile -Command "Get-Content -Tail 25 '%LOG%'" 2>nul
echo.
echo   Ye log mujhe bhej dein, main foran fix kar dunga.
echo   Send me this log file and I will fix it immediately.
pause
exit /b 1
