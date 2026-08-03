@echo off
call build.bat
if %ERRORLEVEL% NEQ 0 exit /b %ERRORLEVEL%

echo Launching Web Server Dashboard...
java -cp bin com.taskmanager.Main --web 8080
