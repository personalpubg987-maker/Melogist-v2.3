@echo off
setlocal DisableDelayedExpansion
cd /d "%~dp0"
if not exist "%~dp0MelogistBuild.ps1" (
  echo Start file missing: MelogistBuild.ps1
  pause >nul
  exit /b 1
)
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0MelogistBuild.ps1"
set "BUILD_RC=%ERRORLEVEL%"
if not "%BUILD_RC%"=="0" (
  echo.
  echo Build failed. Press any key to close.
  pause >nul
  exit /b %BUILD_RC%
)
echo.
echo Build and verification finished. Press any key to close.
pause >nul
exit /b 0
