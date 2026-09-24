@echo off
setlocal enabledelayedexpansion
REM Start local dev environment: MySQL 8 (3307) + MinIO (9000/9001)
REM Redis runs as an existing Windows service (6380) - not managed here.
REM Credentials are read from ..\.env.local (gitignored).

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
set "MINIO_HOME=C:\Users\22789\dev\minio"

echo === MySQL 8 ===
netstat -ano | findstr /C:":%MYSQL_PORT% " | findstr /C:LISTENING >nul
if errorlevel 1 (
  echo   starting mysqld on port %MYSQL_PORT% ...
  powershell -NoProfile -Command "Start-Process -FilePath '%MYSQL_HOME%\bin\mysqld.exe' -ArgumentList '--defaults-file=%MYSQL_HOME%\my.ini' -WindowStyle Hidden"
  timeout /t 6 /nobreak >nul
) else (
  echo   already running on port %MYSQL_PORT%
)

echo === MinIO ===
netstat -ano | findstr /C:":9000 " | findstr /C:LISTENING >nul
if errorlevel 1 (
  if exist "%MINIO_HOME%\minio.exe" (
    echo   starting MinIO on 9000 / console 9001 ...
    set "MINIO_ROOT_USER=%MINIO_ROOT_USER%"
    set "MINIO_ROOT_PASSWORD=%MINIO_ROOT_PASSWORD%"
    powershell -NoProfile -Command "Start-Process -FilePath '%MINIO_HOME%\minio.exe' -ArgumentList 'server','%MINIO_HOME%\data','--address',':9000','--console-address',':9001' -WindowStyle Hidden"
  ) else (
    echo   [WARN] %MINIO_HOME%\minio.exe not found - skip
  )
) else (
  echo   already running on port 9000
)

echo === done ===
call "%~dp0status-env.cmd"
