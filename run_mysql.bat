@echo off
echo ============================================================
echo   DriveEasy Rentals - Starting with MySQL Profile
echo   Web Dashboard: http://localhost:8080
echo ============================================================
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
