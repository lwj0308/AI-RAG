@echo off
REM ============================================================
REM   AI Agent - 一键启动脚本 (Windows)
REM   执行前请确保已安装：JDK21, Maven, Node.js, Ollama, MySQL
REM ============================================================

echo.
echo ==========================================
echo   AI Agent - 启动脚本
echo ==========================================
echo.

echo [1/4] 检查 Ollama...
ollama list >nul 2>&1
if errorlevel 1 (
    echo   [!] Ollama 未运行，请先启动 Ollama 应用
    echo       然后按任意键继续...
    pause >nul
) else (
    echo   [OK] Ollama 已运行
)

echo.
echo [2/4] 启动后端 (Spring Boot)...
cd backend
start "AI Agent - Backend" cmd /k "mvn spring-boot:run"
cd ..

echo.
echo [3/4] 等待后端启动 (30秒)...
timeout /t 30 /nobreak >nul

echo.
echo [4/4] 启动前端 (Vue3)...
cd frontend
if not exist node_modules (
    echo   首次运行，正在安装依赖...
    call npm install
)
start "AI Agent - Frontend" cmd /k "npm run dev"
cd ..

echo.
echo ==========================================
echo   🎉 启动完成！
echo   前端: http://localhost:5173
echo   后端: http://localhost:8080/api/health
echo ==========================================
echo.
pause
