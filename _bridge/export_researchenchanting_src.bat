@echo off
rem Zips the enchanting mod's source (mods\researchenchanting\src) into this _bridge folder for Claude.
cd /d "%~dp0.."
powershell -NoProfile -Command "Compress-Archive -Force -Path 'mods\researchenchanting\src' -DestinationPath '_bridge\researchenchanting_src.zip'"
if exist "_bridge\researchenchanting_src.zip" (echo Done - tell Claude "exported".) else (echo FAILED - the zip was not made.)
pause
