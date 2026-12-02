# 前台启动应用（先启动 MySQL，并执行过 dev-build.cmd）
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '_env.ps1')

$jar = Get-ChildItem (Join-Path $root 'target\*.jar') -ErrorAction SilentlyContinue |
    Where-Object { $_.Name -notlike '*.original' } |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1

if (-not $jar) {
    throw 'target 下没有 jar，请先运行 .\scripts\dev-build.cmd'
}

Write-Host "启动 $($jar.Name)" -ForegroundColor Cyan
& (Join-Path $dev 'jdk\bin\java.exe') -jar $jar.FullName
