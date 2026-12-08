@echo off
rem Empyrean Engines release tasks: build the server pack, or commit and push to GitHub.
rem Double-click for the menu, or run "release server" / "release push".
setlocal
cd /d "%~dp0"

set "OPT=%~1"
if not "%OPT%"=="" goto pick
echo.
echo  Empyrean Engines - release
echo  --------------------------
echo   1  server   Build the server pack
echo   2  push     Commit everything and push to GitHub
echo.
set "OPT="
set /p "OPT=Choose: "

:pick
if /i "%OPT%"=="1" goto server
if /i "%OPT%"=="server" goto server
if /i "%OPT%"=="2" goto push
if /i "%OPT%"=="push" goto push
echo Unknown option: %OPT%
goto end

:server
echo === Building the server pack (log: build\build-run.log) ===
if not exist build mkdir build
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\build-server.ps1" > "build\build-run.log" 2>&1
if errorlevel 1 ( echo Server build FAILED - see build\build-run.log ) else ( echo Server build OK. )
goto end

:push
set "MSG="
set /p "MSG=Commit message: "
if "%MSG%"=="" set "MSG=Update pack"
git add -A
git commit -m "%MSG%"
git push origin main
goto end

:end
echo.
if "%~1"=="" pause
