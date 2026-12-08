@echo off
rem Runs "empyrean.bat update" without the menu and keeps its output in _bridge\update-run.log (for Claude to read).
cd /d "%~dp0"
call empyrean.bat update > "_bridge\update-run.log" 2>&1
echo Finished - output in _bridge\update-run.log
