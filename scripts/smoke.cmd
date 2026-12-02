@echo off
chcp 65001 >nul
set "NODE=node"
where node >nul 2>nul || set "NODE=C:\Program Files\nodejs\node.exe"
"%NODE%" "%~dp0smoke.mjs" %*
