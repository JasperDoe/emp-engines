@echo off
rem Empyrean Engines: the one launcher. Double-click for the menu, or run "empyrean <option>" (e.g. empyrean update).
setlocal
cd /d "%~dp0"

rem The separate launchers this replaces (and a stray copy of tools\install-client.ps1) go on first run
for %%F in (update-client.bat _apply_mod_src.bat _build_and_install.bat _cleanup_redundant.bat _export_mod_src.bat _push_github.bat _run_build.bat install-client.ps1) do (
  if exist "%%F" del "%%F" && echo Removed old %%F (replaced by empyrean.bat^)
)

set "OPT=%~1"
if not "%OPT%"=="" goto pick
echo.
echo  Empyrean Engines
echo  ----------------
echo   1  update   Update and install the client (applies Claude's changes first, if any)
echo   2  export   Zip the mod sources for Claude
echo   3  server   Build the server pack
echo   4  push     Commit everything and push to GitHub
echo   5  cleanup  Remove files the pack no longer uses (asks first)
echo.
set "OPT=1"
set /p "OPT=Choose [1]: "

:pick
if /i "%OPT%"=="1" goto update
if /i "%OPT%"=="update" goto update
if /i "%OPT%"=="2" goto export
if /i "%OPT%"=="export" goto export
if /i "%OPT%"=="3" goto server
if /i "%OPT%"=="server" goto server
if /i "%OPT%"=="4" goto push
if /i "%OPT%"=="push" goto push
if /i "%OPT%"=="5" goto cleanup
if /i "%OPT%"=="cleanup" goto cleanup
echo Unknown option: %OPT%
goto end

rem ---------------------------------------------------------------------------------------------------------------
:update
if exist "_bridge\mod_src_update.zip" (
  echo === Applying Claude's mod source changes ===
  powershell -NoProfile -Command "Expand-Archive -Force -Path '_bridge\mod_src_update.zip' -DestinationPath 'mods'"
  if errorlevel 1 ( echo Unpacking FAILED. & goto end )
  move /y "_bridge\mod_src_update.zip" "_bridge\mod_src_update.applied.zip" >nul
  echo.
)
set "PY=python"
where py >nul 2>nul && set "PY=py -3"
echo === 1/3  Generating Tiered Foundry resources ===
%PY% tools\foundry\gen.py
if errorlevel 1 ( echo gen.py FAILED: is Python installed? Send the error above to Claude. & goto end )
rem the art scripts need Pillow: install it quietly if it's missing
%PY% -c "import PIL" 2>nul || %PY% -m pip install --quiet --user pillow
%PY% tools\art\tiered_foundry.py
if errorlevel 1 echo   (skipped: the controller, drain and duct textures keep their last version)
%PY% tools\art\foundry_glass.py
if errorlevel 1 echo   (skipped: Reinforced Foundry Glass keeps its last textures)
echo.
echo === 2/3  Updating mods and building (first time after new mods: several minutes) ===
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\build-mods.ps1"
if errorlevel 1 ( echo Build FAILED. Send build-mods.log to Claude. & goto end )
echo.
echo === 3/3  Installing into the CurseForge profile ===
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\install-client.ps1"
echo.
echo Done. Close the game if it was open, then launch the profile.
goto end

:export
if not exist _bridge mkdir _bridge
powershell -NoProfile -Command "Compress-Archive -Force -Path 'mods\tieredfoundry\src' -DestinationPath '_bridge\tieredfoundry_src.zip'; Compress-Archive -Force -Path 'mods\emp_engines\src' -DestinationPath '_bridge\emp_engines_src.zip'"
echo Done - tell Claude "exported".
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

:cleanup
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\cleanup-redundant.ps1"
goto end

:end
echo.
if "%~1"=="" pause
