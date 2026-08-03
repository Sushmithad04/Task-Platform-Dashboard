@echo off
call build.bat
if %ERRORLEVEL% NEQ 0 exit /b %ERRORLEVEL%

echo Executing Automated Task Persistence Test Suite...
java -cp bin com.taskmanager.TaskPersistenceTest
