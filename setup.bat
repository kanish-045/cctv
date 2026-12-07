@echo off
title Setup SentinelCCTV
echo ===================================================================
echo Setting up SentinelCCTV Dependencies (Python + Node.js)
echo ===================================================================
echo.
echo 1. Setting up Python virtual environment...
cd /d "%~dp0python"
python -m venv venv
call venv\Scripts\activate.bat
pip install -r requirements.txt

echo.
echo 2. Setting up React frontend dependencies...
cd /d "%~dp0frontend\frontend"
call npm install

echo.
echo ===================================================================
echo Setup Complete!
echo You can now run:
echo   - run_desktop_app.bat  (For SafeFace Desktop GUI)
echo   - run_all.bat          (For Full-Stack Web Platform)
echo ===================================================================
pause
