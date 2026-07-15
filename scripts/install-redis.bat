@echo off
chcp 65001 >nul
echo ========================================
echo   Redis Windows 安装脚本
echo ========================================
echo.

set "REDIS_DIR=C:\Redis"
set "ZIP_FILE=%TEMP%\Redis-x64.zip"

:: 如果已经装过了就跳过
if exist "%REDIS_DIR%\redis-server.exe" (
    echo [√] Redis 已安装在 %REDIS_DIR%
    goto :check_running
)

echo [1/3] 下载 Redis...
echo.

:: 尝试多个下载源（国内优先）
set "DOWNLOADED=0"

:: 源1: ghproxy 代理
if %DOWNLOADED%==0 (
    echo 尝试源1: ghproxy 代理...
    curl -L -o "%ZIP_FILE%" "https://ghproxy.net/https://github.com/tporadowski/redis/releases/download/v5.0.14.1/Redis-x64-5.0.14.1.zip" -# --connect-timeout 10 --max-time 120 2>&1
    if exist "%ZIP_FILE%" (
        powershell -Command "if ((Get-Item '%ZIP_FILE%').Length -gt 1000000) { exit 0 } else { exit 1 }"
        if %errorlevel%==0 set "DOWNLOADED=1"
    )
)

:: 源2: GitHub 加速站2
if %DOWNLOADED%==0 (
    echo 尝试源2: github.moeyy.xyz 代理...
    curl -L -o "%ZIP_FILE%" "https://github.moeyy.xyz/https://github.com/tporadowski/redis/releases/download/v5.0.14.1/Redis-x64-5.0.14.1.zip" -# --connect-timeout 10 --max-time 120 2>&1
    if exist "%ZIP_FILE%" (
        powershell -Command "if ((Get-Item '%ZIP_FILE%').Length -gt 1000000) { exit 0 } else { exit 1 }"
        if %errorlevel%==0 set "DOWNLOADED=1"
    )
)

:: 源3: GitHub 直连（如果你有 VPN）
if %DOWNLOADED%==0 (
    echo 尝试源3: GitHub 直连...
    curl -L -o "%ZIP_FILE%" "https://github.com/tporadowski/redis/releases/download/v5.0.14.1/Redis-x64-5.0.14.1.zip" -# --connect-timeout 10 --max-time 120 2>&1
    if exist "%ZIP_FILE%" (
        powershell -Command "if ((Get-Item '%ZIP_FILE%').Length -gt 1000000) { exit 0 } else { exit 1 }"
        if %errorlevel%==0 set "DOWNLOADED=1"
    )
)

if %DOWNLOADED%==0 (
    echo.
    echo [×] 自动下载失败！请手动下载：
    echo     用浏览器打开: https://ghproxy.net/https://github.com/tporadowski/redis/releases/download/v5.0.14.1/Redis-x64-5.0.14.1.zip
    echo     或者直接访问 GitHub Releases 页面下载 Redis-x64-5.0.14.1.zip
    echo     下载后把 zip 文件放到 %TEMP%\Redis-x64.zip
    echo     然后重新运行本脚本
    echo.
    pause
    exit /b 1
)

echo [√] 下载完成!

echo.
echo [2/3] 解压到 %REDIS_DIR%...
if exist "%REDIS_DIR%" rmdir /s /q "%REDIS_DIR%"
powershell -Command "Expand-Archive -Path '%ZIP_FILE%' -DestinationPath '%REDIS_DIR%'" -Force

:: Redis zip 里可能有一层子目录，移动出来
if exist "%REDIS_DIR%\Redis-x64-5.0.14.1\redis-server.exe" (
    move /Y "%REDIS_DIR%\Redis-x64-5.0.14.1\*" "%REDIS_DIR%\" >nul 2>&1
    rmdir /s /q "%REDIS_DIR%\Redis-x64-5.0.14.1" 2>nul
)

echo [√] 解压完成!

:: 添加到 PATH（可选）
echo.
echo [3/3] 配置环境...
setx PATH "%PATH%;%REDIS_DIR%" >nul 2>&1

:: 安装为 Windows 服务（开机自启）
echo 正在将 Redis 安装为 Windows 服务...
"%REDIS_DIR%\redis-server.exe" --service-install "%REDIS_DIR%\redis.windows.conf" --loglevel verbose
"%REDIS_DIR%\redis-server.exe" --service-start

echo.
echo ========================================
echo   [√] Redis 安装完成！
echo ========================================
echo.
echo   安装目录: %REDIS_DIR%
echo   服务状态: 已启动
echo   端口: 6379
echo   密码: 无（本地开发默认无密码）
echo.
echo   验证: redis-cli ping
echo   管理: 服务名 Redis，可在 services.msc 中管理
echo.
pause
exit /b 0

:check_running
echo.
echo 检查 Redis 运行状态...
"%REDIS_DIR%\redis-cli.exe" ping >nul 2>&1
if %errorlevel%==0 (
    echo [√] Redis 正在运行，PING 返回 PONG
) else (
    echo [!] Redis 未运行，正在启动...
    "%REDIS_DIR%\redis-server.exe" --service-start
    timeout /t 2 >nul
    "%REDIS_DIR%\redis-cli.exe" ping >nul 2>&1
    if %errorlevel%==0 (
        echo [√] Redis 已启动
    ) else (
        echo [!] 无法启动 Redis 服务，尝试直接启动...
        start "" "%REDIS_DIR%\redis-server.exe" "%REDIS_DIR%\redis.windows.conf"
    )
)
echo.
echo 验证: redis-cli ping
pause
exit /b 0
