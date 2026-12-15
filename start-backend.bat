@echo off
cd /d "%~dp0backend"
echo Starting AUTOINTEL Spring Boot + MySQL backend on http://localhost:8000 ...
mvn spring-boot:run
pause
