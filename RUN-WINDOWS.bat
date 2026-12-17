@echo off
cd /d "%~dp0"
echo ========================================
echo       StudyBloom AI Study Planner
echo ========================================
if not exist data mkdir data
javac --add-modules jdk.httpserver -encoding UTF-8 -d out src\StudyPlanner.java
if errorlevel 1 (echo Java compilation failed. Install JDK 17 or newer.&pause&exit /b 1)
echo.
echo Starting StudyBloom at http://localhost:8080
echo No API key is needed for offline study tools. Live AI is optional.
echo Keep this window open while using the website.
java --add-modules jdk.httpserver -cp out StudyPlanner
pause
