@echo off
rem Zips the ground raid mod's source (mods\silentraids\src) into this _bridge folder for Claude.
cd /d "%~dp0.."
powershell -NoProfile -Command "Compress-Archive -Force -Path 'mods\silentraids\src' -DestinationPath '_bridge\silentraids_src.zip'"
if exist "_bridge\silentraids_src.zip" (echo Done - tell Claude "exported".) else (echo FAILED - the zip was not made.)
pause
