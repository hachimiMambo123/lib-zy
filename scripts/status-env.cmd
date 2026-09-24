@echo off
REM Show local dev environment status.
echo === local dev environment ===
call :chk 3307 "MySQL 8        "
call :chk 6380 "Redis          "
call :chk 9000 "MinIO API      "
call :chk 9001 "MinIO Console  "
exit /b 0

:chk
netstat -ano | findstr /C:":%~1 " | findstr /C:LISTENING >nul
if errorlevel 1 (echo   [DOWN] %~2 port %~1) else (echo   [ UP ] %~2 port %~1)
exit /b 0
