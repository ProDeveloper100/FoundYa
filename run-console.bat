@echo off
cd /d "%~dp0"
title FoundYa: Item Matching & Detection System (Console Mode)
echo =================================================================
echo   Starting FoundYa with Live Console Logs...
echo =================================================================
java -cp "lib\*;bin" foundya.Main
pause
