@echo off
chcp 65001 >nul
cd /d %~dp0

rem 优先使用本机已有的 JDK（如 D:\soft\Java\jdk-19），找不到就用 PATH 里的 java
if exist "D:\soft\Java\jdk-19\bin\javac.exe" set "PATH=D:\soft\Java\jdk-19\bin;%PATH%"

echo === 编译 ===
if not exist out mkdir out
dir /s /b src\*.java > sources.txt
javac -encoding UTF-8 -cp "lib\mysql-connector-j-8.0.33.jar" -d out @sources.txt
if errorlevel 1 (
    echo 编译失败，请检查上方错误信息。
    pause
    exit /b 1
)

echo === 启动 ===
java -cp "out;lib\mysql-connector-j-8.0.33.jar" com.hotel.Main
pause
