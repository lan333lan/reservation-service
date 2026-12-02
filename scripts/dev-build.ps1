# 编译 + 打包（测试单独跑 dev-test.cmd）
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '_env.ps1')

$env:JAVA_HOME = Join-Path $dev 'jdk'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

& (Join-Path $dev 'maven\bin\mvn.cmd') `
    -s (Join-Path $dev 'maven-settings.xml') `
    -f (Join-Path $root 'pom.xml') `
    -B -DskipTests package

exit $LASTEXITCODE
