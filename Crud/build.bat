@echo off
echo ===================================================
echo   COMPILING JAVA TASK CRUD PLATFORM
echo ===================================================

if not exist bin mkdir bin

javac -d bin -sourcepath src;test ^
  src\com\taskmanager\model\*.java ^
  src\com\taskmanager\exception\*.java ^
  src\com\taskmanager\repository\*.java ^
  src\com\taskmanager\service\*.java ^
  src\com\taskmanager\ui\cli\*.java ^
  src\com\taskmanager\ui\gui\*.java ^
  src\com\taskmanager\server\*.java ^
  src\com\taskmanager\Main.java ^
  test\com\taskmanager\TaskPersistenceTest.java

if %ERRORLEVEL% EQU 0 (
    echo [SUCCESS] Compilation finished cleanly! Output in bin/
) else (
    echo [ERROR] Compilation failed. Check syntax error messages above.
)
