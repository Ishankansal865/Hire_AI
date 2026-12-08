@echo off
setlocal EnableDelayedExpansion
title HireAI launcher
cd /d "%~dp0"

rem  Usage:  double-click            -> runs with the built-in H2 database (no PostgreSQL needed)
rem          start-hireai.bat postgres -> runs with PostgreSQL (run setup-postgres.bat once first)

set "PROFILE_ARG=-Dspring-boot.run.profiles=dev"
set "DBNAME=built-in H2 database"
if /i "%~1"=="postgres" (
  set "PROFILE_ARG="
  set "DBNAME=PostgreSQL"
)

echo.
echo  ==============================================
echo     HireAI - starting backend and frontend
echo     Database: %DBNAME%
echo  ==============================================
echo.

echo [1/5] Checking required tools...
where java >nul 2>&1 || (echo   [X] Java not found. Install JDK 17 from https://adoptium.net and tick "Set JAVA_HOME". & goto :fail)
where mvn  >nul 2>&1 || (echo   [X] Maven not found. Follow the Maven steps in SETUP.txt. & goto :fail)
where npm  >nul 2>&1 || (echo   [X] Node.js not found. Install the LTS version from https://nodejs.org & goto :fail)
for /f "tokens=3" %%v in ('java -version 2^>^&1 ^| findstr /i "version"') do set "JV=%%~v"
for /f "delims=." %%m in ("!JV!") do set "JMAJOR=%%m"
echo   Java !JV!   OK
if !JMAJOR! LSS 17 (echo   [X] Java 17 or newer is required. & goto :fail)
echo   Maven      OK
echo   Node.js    OK

echo.
echo [2/5] Checking ports 8080 and 5173...
set "BACKEND_RUNNING="
node "%~dp0hireai-helper.js" check && set "BACKEND_RUNNING=1"
if defined BACKEND_RUNNING (
  echo   Backend is already running - it will be reused
) else (
  netstat -ano | findstr /r /c:":8080 .*LISTENING" >nul && (echo   [!] Port 8080 is used by another program. Close it, then run this again. & goto :fail)
)
netstat -ano | findstr /r /c:":5173 .*LISTENING" >nul && (echo   [!] Port 5173 is already in use. Close the old frontend window, then run this again. & goto :fail)
echo   Ports OK

echo.
echo [3/5] Preparing the frontend...
if not exist "frontend\node_modules\.bin\vite.cmd" (
  echo   Installing frontend packages - first time only, takes 1-3 minutes...
  pushd frontend
  call npm install || (popd & echo   [X] npm install failed. Check your internet connection. & goto :fail)
  popd
) else (
  echo   Frontend packages already installed
)

echo.
echo [4/5] Starting the backend...
if exist "%~dp0mail-settings.bat" (
  call "%~dp0mail-settings.bat"
  echo   E-mail settings loaded from mail-settings.bat
) else (
  echo   E-mail is off - see mail-settings.example.bat to turn it on
)
if not defined BACKEND_RUNNING (
  echo   A new window opens. The first start downloads libraries, which can take a few minutes.
  start "HireAI backend (close to stop)" /D "%~dp0backend" cmd /k mvn spring-boot:run %PROFILE_ARG%
)
echo   Waiting for the backend to be ready...
node "%~dp0hireai-helper.js" wait
if errorlevel 1 (echo   [X] Backend did not start within 10 minutes. Read the error in the backend window. & goto :fail)
echo   Backend is running at http://localhost:8080

echo.
echo [5/5] Starting the frontend - a new window opens...
start "HireAI frontend (close to stop)" /D "%~dp0frontend" cmd /k npm run dev
timeout /t 6 /nobreak >nul
start "" http://localhost:5173

echo.
echo  ==============================================
echo   HireAI is running:  http://localhost:5173
echo.
echo   Demo logins (password: password123)
echo     Recruiter:  recruiter@hireai.dev
echo     Candidate:  candidate@hireai.dev
echo.
echo   To stop: close the "HireAI backend" and "HireAI frontend" windows.
echo  ==============================================
echo.
pause
exit /b 0

:fail
echo.
echo  Setup stopped. Fix the problem above and run start-hireai.bat again.
pause
exit /b 1
