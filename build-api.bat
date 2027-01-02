@echo off
setlocal enabledelayedexpansion
cd /d "%~dp0"

echo === NoctoFabricAPI Build [MC 26.4.1 / Gradle 9.8.0 Kotlin DSL / Java 25 / Zero Fabric API] ===
echo.

rem Copy Gradle Wrapper scripts from sibling NoctoFabric if missing (keeps gradle-wrapper.properties at 9.8.0)
if not exist "gradlew.bat" (
    if exist "..\NoctoFabric\gradlew.bat" copy /y "..\NoctoFabric\gradlew.bat" "gradlew.bat" >nul
    if exist "..\NoctoFabric\gradlew" copy /y "..\NoctoFabric\gradlew" "gradlew" >nul
    if not exist "gradle\wrapper" mkdir "gradle\wrapper"
    if exist "..\NoctoFabric\gradle\wrapper\gradle-wrapper.jar" copy /y "..\NoctoFabric\gradle\wrapper\gradle-wrapper.jar" "gradle\wrapper\gradle-wrapper.jar" >nul
    echo [WRAPPER] Synced Gradle Wrapper from ..\NoctoFabric [9.8.0]
)

set "JDK25_HOME="
if defined JAVA_HOME (
    echo %JAVA_HOME% | findstr /i "25" >nul
    if not errorlevel 1 if exist "%JAVA_HOME%\bin\java.exe" set "JDK25_HOME=%JAVA_HOME%"
)
if not defined JDK25_HOME call :find_jdk25 "%USERPROFILE%\.jdks"
if not defined JDK25_HOME call :find_jdk25 "C:\Program Files\Eclipse Adoptium"
if not defined JDK25_HOME call :find_jdk25 "C:\Program Files\Java"
if not defined JDK25_HOME call :find_jdk25 "C:\Program Files\Microsoft"
if not defined JDK25_HOME call :find_jdk25 "C:\Program Files\Zulu"
if not defined JDK25_HOME call :find_jdk25 "D:\Java"
if not defined JDK25_HOME call :find_jdk25 "D:\jdks"

if not defined JDK25_HOME (
    echo [ERROR] JDK 25 not found. Set JAVA_HOME to your JDK 25 directory and rerun.
    pause
    exit /b 1
)

set "JAVA_HOME=%JDK25_HOME%"
set "PATH=%JAVA_HOME%\bin;%PATH%"
echo [JAVA] Using JDK 25: %JAVA_HOME%

echo [GRADLE] Running gradlew.bat build publishToMavenLocal publishAllPublicationsToNoctoPagesRepository --stacktrace ...
call gradlew.bat build publishToMavenLocal publishAllPublicationsToNoctoPagesRepository --stacktrace
if not "%errorlevel%"=="0" (
    echo.
    echo [ERROR] Build failed with exit code %errorlevel%.
    pause
    exit /b %errorlevel%
)

echo.
echo === Built Artifacts ===
if exist "build\libs" (
    for %%J in ("build\libs\*.jar") do echo   -^> %%~fJ
)
if exist "nocto-fabric-compat\build\libs" (
    for %%J in ("nocto-fabric-compat\build\libs\*.jar") do echo   -^> %%~fJ
)
echo.
echo [DONE] NoctoFabricAPI built and published to Maven Local!
pause
exit /b 0

:find_jdk25
if defined JDK25_HOME exit /b 0
if not exist "%~1" exit /b 0
for /d %%D in ("%~1\*25*") do (
    if exist "%%~fD\bin\java.exe" (
        set "JDK25_HOME=%%~fD"
        exit /b 0
    )
)
exit /b 0
