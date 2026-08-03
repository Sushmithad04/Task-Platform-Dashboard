@echo off
call build.bat
if %ERRORLEVEL% NEQ 0 exit /b %ERRORLEVEL%

echo Launching Swing Graphical User Interface...
java -cp bin com.taskmanager.Main --gui
