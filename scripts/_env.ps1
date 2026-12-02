# 被其他脚本 dot-source：定位项目根目录和 dev-env（JDK / Maven / MySQL）
$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot

$candidates = @()
if ($env:RESERVATION_DEV_HOME) { $candidates += $env:RESERVATION_DEV_HOME }
$candidates += (Join-Path $root '..\dev-env')
$candidates += 'C:\Users\lanlan\Documents\deepseek-harness\default-workspace\dev-env'

$found = $candidates | Where-Object { $_ -and (Test-Path (Join-Path $_ 'jdk\bin\java.exe')) } | Select-Object -First 1
if (-not $found) {
    throw "找不到 dev-env（需要 jdk / maven / mysql）。请设置环境变量 RESERVATION_DEV_HOME 指向它。"
}
$dev = (Resolve-Path $found).Path
