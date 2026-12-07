@echo off
title SafeFace Desktop System (Paper Figures 8, 10, 11, 12)
echo ========================================================
echo Starting SafeFace Desktop Intruder Detection System...
echo ========================================================
cd /d "%~dp0python"
call venv\Scripts\activate.bat
python safeface_gui.py
pause
