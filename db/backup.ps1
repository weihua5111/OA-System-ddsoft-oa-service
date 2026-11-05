<#
.SYNOPSIS
  PostgreSQL 数据库备份脚本

.DESCRIPTION
  备份 oa-postgres Docker 容器中的 postgres 数据库，
  备份文件名包含日期，可定时执行。

.NOTES
  数据库信息：
    主机：127.0.0.1:5432
    数据库：postgres
    用户名：postgres
    容器名：oa-postgres

.EXAMPLE
  .\backup.ps1
  手动执行一次备份

.EXAMPLE
  通过 Windows 任务计划程序定时执行：
    程序：powershell.exe
    参数：-File "D:\dev\oa-service\db\backup.ps1"
    触发：每天凌晨 2 点执行
#>

# ============== 配置区 ==============
$ContainerName = "oa-postgres"
$DbUser = "postgres"
$DbName = "postgres"
$BackupDir = "D:\dev\oa-service\db"
# 保留最近多少天的备份（0 表示不清理）
$KeepDays = 7
# ====================================

# 切换到脚本所在目录
Set-Location $BackupDir

# 生成备份文件名（格式：postgres_backup_yyyyMMdd_HHmmss.sql）
$timestamp = Get-Date -Format "yyyyMMdd_HHmmss"
$backupFile = Join-Path $BackupDir "postgres_backup_$timestamp.sql"
$logFile = Join-Path $BackupDir "backup_log.txt"

# 记录日志
function Write-Log {
    param([string]$message)
    $logTime = Get-Date -Format "yyyy-MM-dd HH:mm:ss"
    $logLine = "[$logTime] $message"
    Write-Host $logLine
    Add-Content -Path $logFile -Value $logLine -Encoding UTF8
}

Write-Log "========== 开始备份 =========="
Write-Log "容器：$ContainerName"
Write-Log "数据库：$DbName"
Write-Log "备份文件：$backupFile"

try {
    # 执行备份
    $startTime = Get-Date
    docker exec $ContainerName pg_dump -U $DbUser -d $DbName > $backupFile
    $endTime = Get-Date
    $duration = ($endTime - $startTime).TotalSeconds

    # 检查备份文件大小
    $fileSize = (Get-Item $backupFile).Length
    $fileSizeMB = [math]::Round($fileSize / 1MB, 2)

    Write-Log "备份完成，大小：${fileSizeMB} MB，耗时：${duration} 秒"

    # 清理旧备份
    if ($KeepDays -gt 0) {
        $cutoffDate = (Get-Date).AddDays(-$KeepDays)
        $oldFiles = Get-ChildItem -Path $BackupDir -Filter "postgres_backup_*.sql" | Where-Object { $_.LastWriteTime -lt $cutoffDate }

        if ($oldFiles.Count -gt 0) {
            Write-Log "清理 $($KeepDays) 天前的旧备份："
            foreach ($f in $oldFiles) {
                $sizeMB = [math]::Round($f.Length / 1MB, 2)
                Write-Log "  删除：$($f.Name)（${sizeMB} MB）"
                Remove-Item $f.FullName -Force
            }
        }
    }

    # 列出当前所有备份
    $allBackups = Get-ChildItem -Path $BackupDir -Filter "postgres_backup_*.sql" | Sort-Object LastWriteTime -Descending
    Write-Log "当前共有 $($allBackups.Count) 个备份文件："
    foreach ($f in $allBackups) {
        $sizeMB = [math]::Round($f.Length / 1MB, 2)
        $dateStr = $f.LastWriteTime.ToString("yyyy-MM-dd HH:mm:ss")
        Write-Log "  $($f.Name) - ${sizeMB} MB - $dateStr"
    }

    Write-Log "========== 备份成功 =========="
    exit 0
} catch {
    Write-Log "备份失败：$($_.Exception.Message)"
    Write-Log "========== 备份失败 =========="
    exit 1
}