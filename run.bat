@echo off
echo ============================================================
echo   DriveEasy Rentals - Car Rental and Fleet Management System
echo   Web Dashboard: http://localhost:8080
echo ============================================================
where mvn >nul 2>nul
if %ERRORLEVEL% NEQ 0 (
    echo [ERROR] Maven (mvn) is not in PATH.
    echo Open this folder in IntelliJ IDEA or VS Code (Extension Pack for Java) and Run DriveEasyApplication.java
    pause
    exit /b 1
)
mvn spring-boot:run
