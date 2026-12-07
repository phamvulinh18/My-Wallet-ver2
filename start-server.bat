@echo off
setlocal EnableExtensions
chcp 65001 >nul
title My Wallet TCP Server - Port 9090

set "ROOT_DIR=%~dp0"
set "BACKEND_DIR=%ROOT_DIR%backend"
set "JAR_PATH=%BACKEND_DIR%\target\my-wallet-backend-0.0.1-SNAPSHOT.jar"

set "MYSQL_BIN="
if exist "C:\xampp\mysql\bin\mysqld.exe" set "MYSQL_BIN=C:\xampp\mysql\bin"
if not defined MYSQL_BIN if exist "D:\xampp\mysql\bin\mysqld.exe" set "MYSQL_BIN=D:\xampp\mysql\bin"

echo.
echo ====================================================
echo   MY WALLET  ^|  TCP Socket Server - Port 9090
echo ====================================================
echo.

echo [1/4] Kiem tra MySQL Server tren cong 3307...
netstat -ano | findstr ":3307 " | findstr "LISTENING" >nul 2>&1
if not errorlevel 1 (
    echo       - MySQL dang hoat dong [OK].
    goto :ensure_db
)

if not defined MYSQL_BIN (
    echo       [CANH BAO] Khong tim thay XAMPP MySQL tai C:\xampp hay D:\xampp.
    goto :check_port
)

echo       - Dang khoi dong XAMPP MySQL (%MYSQL_BIN%)...
start "" /B "%MYSQL_BIN%\mysqld.exe" --defaults-file="%MYSQL_BIN%\my.ini"

set /a WAIT_TRIES=0
:wait_mysql
set /a WAIT_TRIES+=1
ping -n 2 127.0.0.1 >nul
netstat -ano | findstr ":3307 " | findstr "LISTENING" >nul 2>&1
if not errorlevel 1 (
    echo       - MySQL da san sang tren cong 3307 sau %WAIT_TRIES%s [OK].
    goto :ensure_db
)
if %WAIT_TRIES% LSS 20 goto :wait_mysql
echo       [CANH BAO] MySQL chua mo cong 3307 sau 20s, van thu khoi dong Server...
goto :check_port

:ensure_db
echo [2/4] Kiem tra co so du lieu my_wallet_db...
if not defined MYSQL_BIN goto :skip_db_init
if not exist "%MYSQL_BIN%\mysql.exe" goto :skip_db_init
"%MYSQL_BIN%\mysql.exe" -h 127.0.0.1 -P 3307 -u root -e "CREATE DATABASE IF NOT EXISTS my_wallet_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;" >nul 2>&1
if not errorlevel 1 goto :db_ok
echo       - Dung cau hinh ket noi hien tai tren 127.0.0.1:3307.
goto :check_port
:db_ok
echo       - Database my_wallet_db da san sang [OK].
goto :check_port
:skip_db_init
echo       - Bo qua buoc tao DB tu dong (khong co mysql.exe).

:check_port
echo [3/4] Giai phong cong TCP 9090 neu dang bi chiem...
for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":9090 " ^| findstr "LISTENING"') do (
    taskkill /F /PID %%a >nul 2>&1
)
ping -n 2 127.0.0.1 >nul
echo       - Cong 9090 da san sang [OK].

if not exist "%JAR_PATH%" (
    echo.
    echo [LOI] Khong tim thay file JAR: "%JAR_PATH%"
    echo       Vui long build backend truoc khi chay.
    echo.
    pause
    exit /b 1
)

where java >nul 2>&1
if errorlevel 1 (
    echo.
    echo [LOI] Khong tim thay lenh java trong PATH.
    echo.
    pause
    exit /b 1
)

echo [4/4] Khoi chay giao dien My Wallet TCP Server...
echo       Nhan nut "+ Mo Client" tren cua so Server de mo them Client.
echo.
cd /d "%BACKEND_DIR%"
java -jar "%JAR_PATH%" --spring.main.banner-mode=off
set "EXIT_CODE=%ERRORLEVEL%"

echo.
echo Server da dung lai [Ma thoat: %EXIT_CODE%].
pause
endlocal
