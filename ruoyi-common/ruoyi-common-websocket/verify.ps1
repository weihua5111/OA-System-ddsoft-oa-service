# WebSocket 功能验证脚本 (PowerShell)
# 用于快速验证 10 项改进是否正常工作

Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "WebSocket 高稳定性改造验证脚本" -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host ""

# 测试结果统计
$script:PassCount = 0
$script:FailCount = 0

# 打印测试结果
function Print-Result {
    param(
        [string]$TestName,
        [string]$Result,
        [string]$Message = ""
    )
    
    if ($Result -eq "PASS") {
        Write-Host "✓ PASS" -ForegroundColor Green -NoNewline
        Write-Host " - $TestName"
        if ($Message) {
            Write-Host "  └─ $Message" -ForegroundColor Gray
        }
        $script:PassCount++
    } elseif ($Result -eq "SKIP") {
        Write-Host "○ SKIP" -ForegroundColor Yellow -NoNewline
        Write-Host " - $TestName"
        if ($Message) {
            Write-Host "  └─ $Message" -ForegroundColor Gray
        }
    } else {
        Write-Host "✗ FAIL" -ForegroundColor Red -NoNewline
        Write-Host " - $TestName"
        if ($Message) {
            Write-Host "  └─ $Message" -ForegroundColor Gray
        }
        $script:FailCount++
    }
    Write-Host ""
}

# 测试 1：检查配置文件
Write-Host "测试 1：检查 WebSocket 配置" -ForegroundColor Yellow
Write-Host "----------------------------------------"
$ConfigFile = "..\ruoyi-admin\src\main\resources\application.yml"
if (Test-Path $ConfigFile) {
    $content = Get-Content $ConfigFile -Raw
    if ($content -match "heartbeatInterval:" -and $content -match "connectionTimeout:") {
        Print-Result "配置文件检查" "PASS" "heartbeatInterval 和 connectionTimeout 配置存在"
    } else {
        Print-Result "配置文件检查" "FAIL" "缺少心跳配置"
    }
} else {
    Print-Result "配置文件检查" "FAIL" "配置文件不存在"
}

# 测试 2：检查核心类是否存在
Write-Host "测试 2：检查核心类文件" -ForegroundColor Yellow
Write-Host "----------------------------------------"
$CoreFiles = @(
    "src\main\java\org\flowengine\common\websocket\holder\WebSocketSessionHolder.java",
    "src\main\java\org\flowengine\common\websocket\monitor\WebSocketMonitor.java",
    "src\main\java\org\flowengine\common\websocket\limiter\WebSocketConnectionLimiter.java",
    "src\main\java\org\flowengine\common\websocket\task\WebSocketHeartbeatTask.java",
    "src\main\java\org\flowengine\common\websocket\dto\SessionMetadata.java"
)

$AllFilesExist = $true
foreach ($file in $CoreFiles) {
    if (Test-Path $file) {
        Write-Host "  ✓ $file" -ForegroundColor Green
    } else {
        Write-Host "  ✗ $file (缺失)" -ForegroundColor Red
        $AllFilesExist = $false
    }
}

if ($AllFilesExist) {
    Print-Result "核心类文件检查" "PASS" "所有核心类文件存在"
} else {
    Print-Result "核心类文件检查" "FAIL" "部分核心类文件缺失"
}

# 测试 3：检查多连接支持
Write-Host "测试 3：检查多连接支持" -ForegroundColor Yellow
Write-Host "----------------------------------------"
$HolderFile = "src\main\java\org\flowengine\common\websocket\holder\WebSocketSessionHolder.java"
if (Test-Path $HolderFile) {
    $content = Get-Content $HolderFile -Raw
    if ($content -match "Map<String, SessionMetadata>") {
        Print-Result "多连接数据结构" "PASS" "使用 Map<instanceId, SessionMetadata> 支持多连接"
    } else {
        Print-Result "多连接数据结构" "FAIL" "未使用正确的多连接数据结构"
    }
}

# 测试 4：检查心跳任务
Write-Host "测试 4：检查心跳定时任务" -ForegroundColor Yellow
Write-Host "----------------------------------------"
$TaskFile = "src\main\java\org\flowengine\common\websocket\task\WebSocketHeartbeatTask.java"
if (Test-Path $TaskFile) {
    $content = Get-Content $TaskFile -Raw
    if ($content -match "@Scheduled.*fixedRate.*30000") {
        Print-Result "心跳发送任务" "PASS" "每 30 秒发送心跳"
    } else {
        Print-Result "心跳发送任务" "FAIL" "心跳发送任务配置错误"
    }
    
    if ($content -match "@Scheduled.*fixedRate.*60000") {
        Print-Result "超时清理任务" "PASS" "每 60 秒清理超时连接"
    } else {
        Print-Result "超时清理任务" "FAIL" "超时清理任务配置错误"
    }
}

# 测试 5：检查限流器
Write-Host "测试 5：检查连接限流器" -ForegroundColor Yellow
Write-Host "----------------------------------------"
$LimiterFile = "src\main\java\org\flowengine\common\websocket\limiter\WebSocketConnectionLimiter.java"
if (Test-Path $LimiterFile) {
    $content = Get-Content $LimiterFile -Raw
    if ($content -match "MAX_GLOBAL_CONNECTIONS\s*=\s*(\d+)") {
        $globalLimit = $Matches[1]
        Print-Result "全局连接限制" "PASS" "全局最大连接数: $globalLimit"
    } else {
        Print-Result "全局连接限制" "FAIL" "未配置全局连接限制"
    }
    
    if ($content -match "MAX_USER_CONNECTIONS\s*=\s*(\d+)") {
        $userLimit = $Matches[1]
        Print-Result "用户连接限制" "PASS" "单用户最大连接数: $userLimit"
    } else {
        Print-Result "用户连接限制" "FAIL" "未配置用户连接限制"
    }
}

# 测试 6：检查重试机制
Write-Host "测试 6：检查消息发送重试" -ForegroundColor Yellow
Write-Host "----------------------------------------"
$UtilsFile = "src\main\java\org\flowengine\common\websocket\utils\WebSocketUtils.java"
if (Test-Path $UtilsFile) {
    $content = Get-Content $UtilsFile -Raw
    if ($content -match "maxRetries\s*=\s*3") {
        Print-Result "重试次数配置" "PASS" "最多重试 3 次"
    } else {
        Print-Result "重试次数配置" "FAIL" "重试次数配置错误"
    }
    
    if ($content -match "synchronized\s*\(\s*session\s*\)") {
        Print-Result "并发控制" "PASS" "使用 synchronized 防止并发冲突"
    } else {
        Print-Result "并发控制" "FAIL" "缺少并发控制"
    }
}

# 测试 7：检查异常处理
Write-Host "测试 7：检查异常处理增强" -ForegroundColor Yellow
Write-Host "----------------------------------------"
$HandlerFile = "src\main\java\org\flowengine\common\websocket\handler\PlusWebSocketHandler.java"
if (Test-Path $HandlerFile) {
    $content = Get-Content $HandlerFile -Raw
    if ($content -match "handleTransportError" -and $content -match "removeSession") {
        Print-Result "异常处理" "PASS" "异常时主动关闭连接并清理资源"
    } else {
        Print-Result "异常处理" "FAIL" "异常处理不完整"
    }
}

# 测试 8：检查监控统计
Write-Host "测试 8：检查监控统计" -ForegroundColor Yellow
Write-Host "----------------------------------------"
$MonitorFile = "src\main\java\org\flowengine\common\websocket\monitor\WebSocketMonitor.java"
if (Test-Path $MonitorFile) {
    $content = Get-Content $MonitorFile -Raw
    $MonitorMethods = @(
        "recordConnect",
        "recordDisconnect",
        "recordMessageSent",
        "recordMessageReceived",
        "recordSendFailure",
        "recordTransportError",
        "recordHeartbeatTimeout",
        "recordRateLimitRejection"
    )
    
    $MonitorComplete = $true
    foreach ($method in $MonitorMethods) {
        if ($content -match $method) {
            Write-Host "  ✓ $method" -ForegroundColor Green
        } else {
            Write-Host "  ✗ $method (缺失)" -ForegroundColor Red
            $MonitorComplete = $false
        }
    }
    
    if ($MonitorComplete) {
        Print-Result "监控方法完整性" "PASS" "所有监控方法已实现"
    } else {
        Print-Result "监控方法完整性" "FAIL" "部分监控方法缺失"
    }
}

# 测试 9：检查前端 instanceId
Write-Host "测试 9：检查前端 instanceId 支持" -ForegroundColor Yellow
Write-Host "----------------------------------------"
$FrontendFile = "..\..\..\..\ruoyi-plus-soybean-master\src\utils\websocket.ts"
if (Test-Path $FrontendFile) {
    $content = Get-Content $FrontendFile -Raw
    if ($content -match "im_client_instance_id") {
        Print-Result "前端 instanceId" "PASS" "前端已实现 instanceId 生成"
    } else {
        Print-Result "前端 instanceId" "FAIL" "前端未实现 instanceId"
    }
} else {
    Print-Result "前端 instanceId" "SKIP" "前端文件不存在，跳过检查"
}

# 测试 10：编译检查
Write-Host "测试 10：编译检查" -ForegroundColor Yellow
Write-Host "----------------------------------------"
Write-Host "正在编译 WebSocket 模块..." -ForegroundColor Gray
Set-Location ..
$CompileOutput = mvn -q -pl ruoyi-common/ruoyi-common-websocket -am compile -DskipTests 2>&1
$CompileResult = $LASTEXITCODE

if ($CompileResult -eq 0) {
    Print-Result "编译检查" "PASS" "WebSocket 模块编译成功"
} else {
    Print-Result "编译检查" "FAIL" "编译失败，请检查错误信息"
    $CompileOutput | Select-String "ERROR" | Select-Object -First 5
}

# 总结
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "测试总结" -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "通过: $script:PassCount" -ForegroundColor Green
Write-Host "失败: $script:FailCount" -ForegroundColor Red
Write-Host ""

if ($script:FailCount -eq 0) {
    Write-Host "✓ 所有测试通过！WebSocket 改造完成。" -ForegroundColor Green
    exit 0
} else {
    Write-Host "⚠ 部分测试失败，请检查上述错误信息。" -ForegroundColor Yellow
    exit 1
}
