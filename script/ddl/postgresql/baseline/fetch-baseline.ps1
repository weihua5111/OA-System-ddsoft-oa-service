<#
.SYNOPSIS
    下载数据库基线 dump（不在版本库内，走 Release 附件）。

.DESCRIPTION
    flowengine_baseline_20261201.dump 是 10MB 进制文件且含演示账号数据，
    2026-12-04 起从版本库移除（见 .gitignore 末段说明）。缺少它时，空库跑 Flyway
    只能建出约 640/1236 张表，应用起不来 —— 所以新环境必须先拿到它。

.EXAMPLE
    .\fetch-baseline.ps1
    .\fetch-baseline.ps1 -BaseUrl https://内网制品库/baseline
    .\fetch-baseline.ps1 -Force
#>
[CmdletBinding()]
param(
    [string]$BaseUrl = $(if ($env:BASELINE_URL) { $env:BASELINE_URL } else { 'https://github.com/llm52283/ddsoft-oa-service/releases/download/v6.0.0' }),
    [switch]$Force
)

$ErrorActionPreference = 'Stop'
$file = 'flowengine_baseline_20261201.dump'
$expected = '1A0075C0800E5C662E13A5A8403C379FF87EAFD14C75497DB3038210290338A7'
$dir = Split-Path -Parent $MyInvocation.MyCommand.Path
$target = Join-Path $dir $file

if ((Test-Path $target) -and (-not $Force)) {
    Write-Host "[fetch-baseline] 已存在，跳过下载：$target"
} else {
    $url = "$BaseUrl/$file"
    Write-Host "[fetch-baseline] 下载 $url"
    $tmp = "$target.part"
    Invoke-WebRequest -Uri $url -OutFile $tmp -UseBasicParsing
    Move-Item -Force $tmp $target
}

$actual = (Get-FileHash -Algorithm SHA256 -LiteralPath $target).Hash
if ($actual -ne $expected) {
    Write-Host "[fetch-baseline] 校验失败：期望 $expected，实际 $actual" -ForegroundColor Red
    Write-Host "[fetch-baseline] 文件可能损坏或来源不对，已保留待排查：$target" -ForegroundColor Red
    exit 1
}

Write-Host "[fetch-baseline] 校验通过，下一步：" -ForegroundColor Green
Write-Host "  pg_restore -h 127.0.0.1 -U postgres -d postgres --no-owner --no-acl -j 4 `"$target`""
