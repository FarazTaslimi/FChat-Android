@echo off
setlocal
set GRADLE_VERSION=8.12
if "%GRADLE_USER_HOME%"=="" set GRADLE_USER_HOME=%USERPROFILE%\.gradle
set INSTALL_ROOT=%GRADLE_USER_HOME%\wrapper\dists\fchat-gradle-%GRADLE_VERSION%
set INSTALL_DIR=%INSTALL_ROOT%\gradle-%GRADLE_VERSION%
set GRADLE_BIN=%INSTALL_DIR%\bin\gradle.bat
if not exist "%GRADLE_BIN%" (
  if not exist "%INSTALL_ROOT%" mkdir "%INSTALL_ROOT%"
  echo Downloading Gradle %GRADLE_VERSION% for FChaT...
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ProgressPreference='SilentlyContinue'; Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip' -OutFile '%INSTALL_ROOT%\gradle.zip'; Expand-Archive -Path '%INSTALL_ROOT%\gradle.zip' -DestinationPath '%INSTALL_ROOT%' -Force; Remove-Item '%INSTALL_ROOT%\gradle.zip' -Force"
  if errorlevel 1 exit /b 1
)
call "%GRADLE_BIN%" %*
exit /b %ERRORLEVEL%
