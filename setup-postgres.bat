@echo off
rem One-time PostgreSQL setup for HireAI. Right-click this file and choose "Run as administrator".
title HireAI - PostgreSQL setup
cd /d "%~dp0"
net session >nul 2>&1 || (echo [X] Please right-click setup-postgres.bat and choose "Run as administrator". & pause & exit /b 1)

echo Starting the PostgreSQL service...
for /f "tokens=2 delims=:" %%s in ('sc query state^= all ^| findstr /i "SERVICE_NAME:.*postgres"') do set "PGSVC=%%s"
set "PGSVC=%PGSVC: =%"
if "%PGSVC%"=="" (echo [X] No PostgreSQL service found. Install PostgreSQL from https://www.postgresql.org/download/windows/ & pause & exit /b 1)
sc config "%PGSVC%" start= auto >nul
net start "%PGSVC%" >nul 2>&1
echo   Service %PGSVC% is running and set to start automatically.

set "PSQL=psql"
where psql >nul 2>&1 || for /d %%d in ("C:\Program Files\PostgreSQL\*") do if exist "%%d\bin\psql.exe" set "PSQL=%%d\bin\psql.exe"

echo.
echo Creating the hireai user and database.
echo Enter the password of the "postgres" user (the one you chose when installing PostgreSQL):
"%PSQL%" -U postgres -h localhost -f backend\db\init.sql
echo.
echo If the last line says "HireAI database is ready", everything worked.
echo Now run:  start-hireai.bat postgres
pause
