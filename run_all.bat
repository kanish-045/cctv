@echo off
title Launch SentinelCCTV Full Platform
echo ===================================================================
echo Launching SentinelCCTV - Real-Time Intruder Detection System
echo ===================================================================
echo.
echo 1. Launching Spring Boot Backend (Port 8080)...
start "CCTV Backend [8080]" cmd /k "%~dp0run_backend.bat"
timeout /t 5 /nobreak >nul

echo 2. Launching Python AI Service (Port 5000)...
start "CCTV AI Service [5000]" cmd /k "%~dp0run_ai_service.bat"
timeout /t 3 /nobreak >nul

echo 3. Launching React Web Frontend (Port 5173)...
start "CCTV Frontend [5173]" cmd /k "%~dp0run_frontend.bat"
timeout /t 2 /nobreak >nul

echo.
echo Opening Dashboard in your browser...
start http://localhost:5173

echo ===================================================================
echo ALL SERVICES ARE RUNNING!
echo Dashboard: http://localhost:5173
echo Backend:   http://localhost:8080
echo AI Engine: http://localhost:5000
echo ===================================================================
pause
