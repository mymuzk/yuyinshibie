@echo off
chcp 65001 >nul
echo ========================================
echo    CapsWriter Offline - 独立客户端
echo ========================================
echo.

echo 启动 CapsWriter 独立客户端...
echo 包含完整功能：语音识别、热词替换、自动粘贴
echo.

REM 编译项目
mvn clean compile -q

REM 启动独立客户端
mvn exec:java@run-standalone-client

echo.
echo 客户端已关闭。
pause
