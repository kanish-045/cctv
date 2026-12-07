@echo off
title CCTV Frontend (Port 5173)
echo ========================================================
echo Starting CCTV React Frontend on http://localhost:5173...
echo ========================================================
cd /d "%~dp0frontend\frontend"
npm run dev
pause
