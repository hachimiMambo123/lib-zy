@echo off
setlocal enabledelayedexpansion
REM Stop local dev environment: MySQL 8 + MinIO. Redis service is left untouched.

set "ROOT=%~dp0.."
set "ENVF=%ROOT%\.env.local"
if not exist "%ENVF%" (
  echo [ERROR] %ENVF% not found.
  exit /b 1
)
for /f "usebackq tokens=1,* delims==" %%a in ("%ENVF%") do (
  set "k=%%a"
  if not "!k:~0,1!"=="#" if not "!k!"=="" set "%%a=%%b"
)
set "MYSQL_HOME=C:\Users\22789\dev\mysql-8.0.43-winx64"

echo === MySQL 8 ===
"%MYSQL_HOME%\bin\mysqladmin.exe" -h%MYSQL_HOST% -P%MYSQL_PORT% -u%MYSQL_ROOT_USER% -p%MYSQL_ROOT_PASSWORD% shutdown 2>nul
if errorlevel 1 (echo   not running or shutdown failed) else (echo   stopped)

echo === MinIO ===
taskkill /IM minio.exe /F >nul 2>&1
if errorlevel 1 (echo   not running) else (echo   stopped)

echo === Redis: Windows service, left untouched ===
