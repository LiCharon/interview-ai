@echo off
chcp 65001 >nul
echo ============================================
echo   启动面试AI系统
echo ============================================

:: 启动后端
echo [1] 启动后端 (8080)...
start "Backend 8080" cmd /k "cd /d %~dp0 && mvn spring-boot:run"

:: 等后端先起来
echo 等待后端启动 (15秒)...
timeout /t 15 /nobreak >nul

:: 启动前端
echo [2] 启动前端 (3000)...
start "Frontend 3000" cmd /k "cd /d %~dp0frontend && npm run dev"

echo ============================================
echo   后端启动中: http://localhost:8080
echo   前端启动中: http://localhost:3000
echo   等待前端就绪后在浏览器打开上面的地址
echo ============================================
pause
