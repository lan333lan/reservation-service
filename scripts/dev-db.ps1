# 前台启动 MySQL（关掉窗口 MySQL 就停）
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '_env.ps1')

$base = Join-Path $dev 'mysql'
$data = Join-Path $dev 'mysql-data'

Write-Host "MySQL 数据目录: $data" -ForegroundColor Cyan
Write-Host "端口 3306   账号 app / app123456   库 reservation" -ForegroundColor Cyan

& (Join-Path $base 'bin\mysqld.exe') `
    --basedir="$base" `
    --datadir="$data" `
    --port=3306 `
    --mysqlx=0 `
    --character-set-server=utf8mb4 `
    --collation-server=utf8mb4_0900_ai_ci `
    --console
