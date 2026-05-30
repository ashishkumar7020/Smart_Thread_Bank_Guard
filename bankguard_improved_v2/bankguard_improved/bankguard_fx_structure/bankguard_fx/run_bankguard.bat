@echo off
setlocal
cd /d "%~dp0"
set /p CP=<target\classpath.txt
"C:\Program Files\Java\jdk-25\bin\java.exe" --module-path "%CP%" --add-modules javafx.controls,javafx.fxml -cp "target\classes;%CP%" com.bankguard.Main
pause
