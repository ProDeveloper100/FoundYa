@echo off
cd /d "%~dp0"
start "" javaw -cp "lib\*;bin" foundya.Main
exit
