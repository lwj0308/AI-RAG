# AI Agent 一键启动脚本
# 小白讲解：双击这个脚本，MySQL、Redis、后端、前端全部自动启动

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  AI Agent 系统启动脚本" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# 检查 Docker 是否安装
Write-Host "[1/5] 检查 Docker..." -ForegroundColor Yellow
docker --version | Out-Null
if ($LASTEXITCODE -ne 0) {
    Write-Host "❌ Docker 未安装，请先安装 Docker Desktop" -ForegroundColor Red
    exit 1
}
Write-Host "✅ Docker 已安装" -ForegroundColor Green

# 启动 MySQL 和 Redis
Write-Host ""
Write-Host "[2/5] 启动 MySQL 和 Redis (Docker)..." -ForegroundColor Yellow

# 检查并启动 MySQL
$mysqlRunning = docker ps | Select-String "mysql"
if ($mysqlRunning) {
    Write-Host "✅ MySQL 已在运行" -ForegroundColor Green
} else {
    Write-Host "启动 MySQL..." -ForegroundColor Cyan
    docker run -d `
        --name ai-agent-mysql `
        -p 3306:3306 `
        -e MYSQL_ROOT_PASSWORD=root `
        -e MYSQL_DATABASE=ai_agent_db `
        mysql:8.0

    if ($LASTEXITCODE -eq 0) {
        Write-Host "✅ MySQL 启动成功" -ForegroundColor Green
        # 等待 MySQL 就绪
        Start-Sleep -Seconds 10
    } else {
        Write-Host "⚠️ MySQL 启动失败，可能已存在" -ForegroundColor Yellow
    }
}

# 检查并启动 Redis
$redisRunning = docker ps | Select-String "redis"
if ($redisRunning) {
    Write-Host "✅ Redis 已在运行" -ForegroundColor Green
} else {
    Write-Host "启动 Redis..." -ForegroundColor Cyan
    docker run -d `
        --name ai-agent-redis `
        -p 6379:6379 `
        redis:7-alpine

    if ($LASTEXITCODE -eq 0) {
        Write-Host "✅ Redis 启动成功" -ForegroundColor Green
    } else {
        Write-Host "⚠️ Redis 启动失败，可能已存在" -ForegroundColor Yellow
    }
}

# 初始化数据库
Write-Host ""
Write-Host "[3/5] 初始化数据库..." -ForegroundColor Yellow
Start-Sleep -Seconds 5
docker exec -i ai-agent-mysql mysql -uroot -proot < .\backend\db\init.sql 2>$null
if ($LASTEXITCODE -eq 0) {
    Write-Host "✅ 数据库初始化成功" -ForegroundColor Green
} else {
    Write-Host "⚠️ 数据库可能已初始化" -ForegroundColor Yellow
}

# 启动后端
Write-Host ""
Write-Host "[4/5] 启动后端服务..." -ForegroundColor Yellow
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd backend; .\mvnw.cmd spring-boot:run"
Write-Host "✅ 后端启动中（见新窗口）" -ForegroundColor Green
Write-Host "   等待 30 秒让后端完全启动..." -ForegroundColor Cyan
Start-Sleep -Seconds 30

# 启动前端
Write-Host ""
Write-Host "[5/5] 启动前端服务..." -ForegroundColor Yellow
cd frontend
npm install --silent
Start-Process powershell -ArgumentList "-NoExit", "-Command", "npm run dev"
cd ..

Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  🎉 启动完成！" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "前端地址: http://localhost:5173" -ForegroundColor Green
Write-Host "后端地址: http://localhost:8080" -ForegroundColor Green
Write-Host ""
Write-Host "⚠️ 注意：确保 Ollama 服务已启动" -ForegroundColor Yellow
Write-Host "   命令: ollama run qwen2.5" -ForegroundColor Yellow
Write-Host ""
