@echo off
rem Minimal Maven bootstrap for Windows: downloads Maven on first use (see mvnw). Requires Java 21 and PowerShell.
setlocal
set "BASE=%~dp0"
for /f "tokens=2 delims==" %%a in ('findstr /b "distributionUrl=" "%BASE%.mvn\wrapper\maven-wrapper.properties"') do set "URL=%%a"
for %%f in ("%URL%") do set "ZIPNAME=%%~nf"
set "NAME=%ZIPNAME:-bin=%"
set "DIST=%USERPROFILE%\.m2\wrapper\dists\%NAME%"
if not exist "%DIST%\%NAME%\bin\mvn.cmd" (
  mkdir "%DIST%" 2>nul
  powershell -NoProfile -Command "Invoke-WebRequest -Uri '%URL%' -OutFile '%DIST%\maven.zip'; Expand-Archive -Force '%DIST%\maven.zip' '%DIST%'; Remove-Item '%DIST%\maven.zip'"
)
"%DIST%\%NAME%\bin\mvn.cmd" %*
endlocal
