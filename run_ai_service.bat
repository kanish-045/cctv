@echo off
title Python AI Service (Port 5000)
echo ========================================================
echo Starting SentinelCCTV Python AI Service on port 5000...
echo ========================================================
cd /d "%~dp0python"
call venv\Scripts\activate.bat
python app.py
pause
