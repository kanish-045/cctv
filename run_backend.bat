@echo off
title CCTV Spring Boot Backend (Port 8080)
echo ========================================================
echo Starting CCTV Spring Boot Backend on port 8080...
echo ========================================================
cd /d "%~dp0cctvBackend"
call mvnw.cmd spring-boot:run
pause
