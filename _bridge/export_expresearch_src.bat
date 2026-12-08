@echo off
rem Zips the Research Table mod's source (mods\expresearch\src) into this _bridge folder for Claude.
cd /d "%~dp0.."
powershell -NoProfile -Command "Compress-Archive -Force -Path 'mods\expresearch\src' -DestinationPath '_bridge\expresearch_src.zip'"
if exist "_bridge\expresearch_src.zip" (echo Done - tell Claude "exported".) else (echo FAILED - the zip was not made.)
pause
