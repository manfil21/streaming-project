@echo off
REM ============================================
REM Streaming Video Project - Build & Run Script (Windows)
REM ============================================

set SRC_DIR=src
set OUT_DIR=out
set LIB_DIR=lib
set VIDEOS_DIR=videos

if not exist "%OUT_DIR%" mkdir "%OUT_DIR%"
if not exist "%VIDEOS_DIR%" mkdir "%VIDEOS_DIR%"
if not exist "%LIB_DIR%" mkdir "%LIB_DIR%"

REM Classpath: ολα τα JARs μεσα στο lib/
set LIB_CP=
for %%f in (%LIB_DIR%\*.jar) do (
    if defined LIB_CP (
        set LIB_CP=!LIB_CP!;%%f
    ) else (
        set LIB_CP=%%f
    )
)

REM Enable delayed expansion
setlocal enabledelayedexpansion

set LIB_CP=
for %%f in (%LIB_DIR%\*.jar) do (
    if defined LIB_CP (
        set "LIB_CP=!LIB_CP!;%%f"
    ) else (
        set "LIB_CP=%%f"
    )
)

if defined LIB_CP (
    set "CP=%OUT_DIR%;!LIB_CP!"
) else (
    set "CP=%OUT_DIR%"
)

if "%1"=="build" goto build
if "%1"=="server" goto server
if "%1"=="client" goto client
if "%1"=="loadbalancer" goto loadbalancer
if "%1"=="clean" goto clean
if "%1"=="all" goto all
goto usage

:build
echo [BUILD] Μεταγλωττιση...
if not defined LIB_CP (
    echo [ERROR] Δεν βρεθηκαν JAR αρχεια στο lib\ !
    echo [ERROR] Βαλτε τα JAR αρχεια στον φακελο lib\ πρωτα.
    goto end
)
dir /s /b %SRC_DIR%\*.java > sources.txt
javac -cp "!LIB_CP!" -d %OUT_DIR% @sources.txt
if %errorlevel%==0 (
    echo [OK] Build επιτυχης!
) else (
    echo [ERROR] Build απετυχε!
)
del sources.txt
goto end

:server
echo [SERVER] Εκκινηση Server...
java -cp "!CP!" server.ServerGUI
goto end

:client
echo [CLIENT] Εκκινηση Client...
java -cp "!CP!" client.ClientGUI
goto end

:loadbalancer
echo [LB] Εκκινηση Load Balancer...
java -cp "!CP!" server.LoadBalancer
goto end

:clean
echo [CLEAN] Καθαρισμος...
rmdir /s /q %OUT_DIR% 2>nul
del sources.txt server.log client.log 2>nul
echo [OK] Καθαρισμος ολοκληρωθηκε.
goto end

:all
echo [ALL] Build + Εκκινηση...
call %0 build
start "" java -cp "!CP!" server.ServerGUI
timeout /t 2 >nul
start "" java -cp "!CP!" client.ClientGUI
echo [OK] Server & Client ξεκινησαν!
goto end

:usage
echo Χρηση: run.bat {build^|server^|client^|loadbalancer^|clean^|all}
echo.
echo   build          - Μεταγλωττιση project
echo   server         - Εκκινηση Server με GUI
echo   client         - Εκκινηση Client με GUI
echo   loadbalancer   - Εκκινηση Load Balancer
echo   clean          - Καθαρισμος
echo   all            - Build + εκκινηση Server ^& Client
echo.
echo ΣΗΜΑΝΤΙΚΟ: Βεβαιωθειτε οτι υπαρχουν τα JAR αρχεια στο lib\

:end
endlocal
