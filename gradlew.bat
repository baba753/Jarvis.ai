@echo off
if "%DEBUG%"=="" set DEBUG=on
set GRADLE_VERSION=8.7
set GRADLE_DIST_URL=https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip
set CACHE_DIR=%USERPROFILE%\.gradle\wrapper\dists\gradle-%GRADLE_VERSION%-bin
set DIST_ZIP=%CACHE_DIR%\gradle-%GRADLE_VERSION%-bin.zip
set DIST_DIR=%CACHE_DIR%\gradle-%GRADLE_VERSION%

if exist "%DIST_DIR%\bin\gradle.bat" goto execute
if not exist "%CACHE_DIR%" mkdir "%CACHE_DIR%"
powershell -NoProfile -ExecutionPolicy Bypass -Command "Invoke-WebRequest -Uri '%GRADLE_DIST_URL%' -OutFile '%DIST_ZIP%'"
powershell -NoProfile -ExecutionPolicy Bypass -Command "Expand-Archive -Path '%DIST_ZIP%' -DestinationPath '%CACHE_DIR%' -Force"

:execute
"%DIST_DIR%\bin\gradle.bat" %*
