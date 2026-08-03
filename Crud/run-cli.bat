@echo off
call build.bat
if %ERRORLEVEL% NEQ 0 exit /b %ERRORLEVEL%

echo Launching Terminal Menu CLI...
java -cp bin com.taskmanager.Main --cli
