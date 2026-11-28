@echo off
setlocal EnableExtensions
chcp 65001 >nul

REM =========================================================
REM  Mock Watch - LAN multi-device transfer test launcher
REM  Double-click to run, or:  start_mock_watch.bat [2|3|4]
REM  Default: 3 mock watches on ports 9527 / 9528 / 9529
REM  Press Ctrl+C in the window to stop all watches.
REM =========================================================

set "DIR=%~dp0"
set "PY=python"
set "COUNT=%1"
if "%COUNT%"=="" set "COUNT=3"

where %PY% >nul 2>&1
if errorlevel 1 (
  echo [ERROR] Python not found in PATH. Install Python 3 or set PY in this script.
  pause
  exit /b 1
)

echo Starting %COUNT% mock watches. Press Ctrl+C to stop all.
echo.

REM Single Python launcher: no cmd /k nested quotes, no cd-with-trailing-backslash bug.
"%PY%" "%DIR%launch_mock.py" %COUNT%

echo.
echo All watch processes stopped.
pause
