@echo off
chcp 65001 >nul
title Precificacao API - Ver Status
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0servico.ps1" -Acao status
echo.
pause
