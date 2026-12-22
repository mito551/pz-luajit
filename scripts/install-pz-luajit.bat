@echo off
rem install-pz-luajit.bat - wire pz-luajit into Project Zomboid's launcher JSON without ZombieBuddy.
rem
rem   install-pz-luajit.bat [/remove] [game-dir]
rem
rem Install: copies pz-luajit.jar into the game folder, extracts pz-luajit-agent.dll next to it, inserts
rem   -agentpath:<game>\pz-luajit-agent.dll=<game>\pz-luajit.jar
rem (the DLL loads instrument.dll from jre64\bin; a plain -javaagent first cannot) as the FIRST vmArgs entry of ProjectZomboid64.json (ahead of -agentlib:zbNative / ZombieBuddy) and
rem removes the AOT flags that conflict with agents. The original JSON is kept once as
rem ProjectZomboid64.json.bak-pzluajit. Uses the JRE that ships with the game; nothing else to install.
rem Close the game first.
rem
rem Remove: deletes only the pz-luajit entry (-agentpath, or an older -javaagent) (other edits stay; the backup is kept).
rem
rem Kill switch without touching the JSON: put  enabled=false  in %UserProfile%\Zomboid\pz-luajit.properties
setlocal EnableExtensions EnableDelayedExpansion

set "MODE=install"
set "GAME="
:parse
if "%~1"=="" goto parsed
if /i "%~1"=="/remove" (set "MODE=remove") else if /i "%~1"=="--remove" (set "MODE=remove") else set "GAME=%~1"
shift
goto parse
:parsed

if not defined GAME if defined PZ_GAME set "GAME=%PZ_GAME%"

rem --- locate the game folder -------------------------------------------------
if not defined GAME if exist "%CD%\ProjectZomboid64.json" set "GAME=%CD%"
if not defined GAME if exist "%~dp0ProjectZomboid64.json" set "GAME=%~dp0."
if not defined GAME call :findSteam
if not defined GAME (
  echo pz-luajit: could not find the Project Zomboid folder. Run:  install-pz-luajit.bat "D:\SteamLibrary\steamapps\common\ProjectZomboid"
  exit /b 1
)
for %%I in ("%GAME%") do set "GAME=%%~fI"
set "JSON=%GAME%\ProjectZomboid64.json"
if not exist "%JSON%" (
  echo pz-luajit: %JSON% not found
  exit /b 1
)

tasklist /FI "IMAGENAME eq ProjectZomboid64.exe" 2>nul | find /I "ProjectZomboid64.exe" >nul
if not errorlevel 1 (
  echo pz-luajit: the game is running, refusing to touch %JSON%
  exit /b 1
)

rem --- the game's own JRE runs the (tested) JSON editor inside pz-luajit.jar ----
set "JAVA="
if exist "%GAME%\jre64\bin\java.exe" set "JAVA=%GAME%\jre64\bin\java.exe"
if not defined JAVA if exist "%GAME%\jre\bin\java.exe" set "JAVA=%GAME%\jre\bin\java.exe"
if not defined JAVA set "JAVA=java"

set "SRCJAR="
if exist "%~dp0pz-luajit.jar" set "SRCJAR=%~dp0pz-luajit.jar"
if not defined SRCJAR if exist "%~dp042\media\java\pz-luajit.jar" set "SRCJAR=%~dp042\media\java\pz-luajit.jar"
if not defined SRCJAR if exist "%~dp0..\build\pz-luajit.jar" set "SRCJAR=%~dp0..\build\pz-luajit.jar"
if defined SRCJAR for %%I in ("%SRCJAR%") do set "SRCJAR=%%~fI"
set "TARGETJAR=%GAME%\pz-luajit.jar"

if /i "%MODE%"=="remove" (
  if defined SRCJAR (set "RUNJAR=%SRCJAR%") else (set "RUNJAR=%TARGETJAR%")
  if not exist "!RUNJAR!" (
    echo pz-luajit: pz-luajit.jar not found next to this script or in the game folder
    exit /b 1
  )
  "%JAVA%" -cp "!RUNJAR!" pzluajit.agent.LauncherJson remove "%JSON%"
  exit /b !errorlevel!
)

if not defined SRCJAR (
  echo pz-luajit: pz-luajit.jar not found next to this script
  exit /b 1
)
if /i not "%SRCJAR%"=="%TARGETJAR%" (
  copy /y "%SRCJAR%" "%TARGETJAR%" >nul
  if errorlevel 1 (
    echo pz-luajit: could not copy the jar into %GAME%
    exit /b 1
  )
)
rem A launcher that preloads the mod's jar puts it ahead of the agent's on the classpath: both must be one build.
set "MODJAR=%UserProfile%\Zomboid\mods\PZLuaJIT\42\media\java\pz-luajit.jar"
if exist "%MODJAR%" if /i not "%SRCJAR%"=="%MODJAR%" (
  copy /y "%SRCJAR%" "%MODJAR%" >nul
  if errorlevel 1 (
    echo pz-luajit: could not update the mod copy %MODJAR%
    exit /b 1
  )
)
"%JAVA%" -cp "%TARGETJAR%" pzluajit.agent.LauncherJson install "%JSON%" "%TARGETJAR%"
if errorlevel 1 exit /b 1
echo pz-luajit: done. Start the game; %%UserProfile%%\Zomboid\pz-luajit.log shows "active: 9 classes, LuaJIT ...".
exit /b 0

rem --- look for the game via the Steam registry entry and its library folders ---
:findSteam
set "STEAM="
for /f "tokens=2,*" %%A in ('reg query "HKCU\Software\Valve\Steam" /v SteamPath 2^>nul ^| find "SteamPath"') do set "STEAM=%%B"
if defined STEAM set "STEAM=!STEAM:/=\!"
if defined STEAM if exist "!STEAM!\steamapps\common\ProjectZomboid\ProjectZomboid64.json" (
  set "GAME=!STEAM!\steamapps\common\ProjectZomboid"
  goto :eof
)
if defined STEAM if exist "!STEAM!\steamapps\libraryfolders.vdf" (
  for /f usebackq^ tokens^=4^ delims^=^" %%P in (`findstr /c:"\"path\"" "!STEAM!\steamapps\libraryfolders.vdf"`) do (
    set "LIB=%%P"
    set "LIB=!LIB:\\=\!"
    if exist "!LIB!\steamapps\common\ProjectZomboid\ProjectZomboid64.json" set "GAME=!LIB!\steamapps\common\ProjectZomboid"
  )
)
if defined GAME goto :eof
for %%D in ("%ProgramFiles(x86)%\Steam" "%ProgramFiles%\Steam" "C:\Steam" "C:\SteamLibrary" "D:\Steam" "D:\SteamLibrary" "E:\SteamLibrary") do (
  if exist "%%~D\steamapps\common\ProjectZomboid\ProjectZomboid64.json" set "GAME=%%~D\steamapps\common\ProjectZomboid"
)
goto :eof
