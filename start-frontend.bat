@echo off
cd /d "%~dp0frontend"
if not exist node_modules (
  echo Installing packages. This takes a minute the first time...
  call npm install
)
call npm run dev
pause
