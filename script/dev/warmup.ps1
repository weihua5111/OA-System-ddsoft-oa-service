# 后端启动后的热路径预热脚本（20261117-chenweihua）
#
# 【为什么需要】后端重启要 60~120s，起来之后的前 1~2 分钟里，菜单、表单树、报表这些
# 首次访问的接口仍然要 600~2000ms（懒加载 Bean + JIT 还没被触发）。用户在这一刻点页面，
# 就会看到"慢"。跑一遍这个脚本把热路径先走一遍，用户第一次点的时候就已经是热态
# （实测菜单 1985ms → 200ms，表单树 648ms → 100ms 级）。
#
# 【用法】后端起来后执行（它会自己等到 8083 可连）：
#     powershell -ExecutionPolicy Bypass -File script\dev\warmup.ps1
#
# 【安全】只读请求：登录 + 8 个 GET，不改任何业务数据。

param(
    [string]$BaseUrl = 'http://localhost:8083',
    [string]$Username = 'admin',
    # 注意：admin/admin123 为本地/演示环境默认账号，仅用于本机预热；
    #   生产环境必须修改管理员默认密码，切勿在生产沿用 admin123。
    [string]$Password = 'admin123',
    [int]$WaitSeconds = 240
)

$ErrorActionPreference = 'Stop'

# 1) 等端口可连（后端启动期间是拒连，不是慢）
$deadline = (Get-Date).AddSeconds($WaitSeconds)
$conn = $null
while ((Get-Date) -lt $deadline) {
    $conn = Get-NetTCPConnection -LocalPort 8083 -State Listen -ErrorAction SilentlyContinue
    if ($conn) { break }
    Start-Sleep -Seconds 2
}
if (-not $conn) {
    Write-Host "端口 8083 在 $WaitSeconds 秒内仍未监听，请检查后端日志" -ForegroundColor Red
    exit 1
}

# 2) 登录拿令牌（后端字段是 snake_case 的 access_token）
$body = [ordered]@{
    tenantId   = '000000'
    clientId   = 'e5cd7e4891bf95d1d19206ce24a7b32e'
    grantType  = 'password'
    username   = $Username
    password   = $Password
} | ConvertTo-Json

$login = Invoke-RestMethod -Uri "$BaseUrl/auth/login" -Method Post -ContentType 'application/json' -Body $body -TimeoutSec 60
if ($login.code -ne 200 -or -not $login.data.access_token) {
    Write-Host "登录失败：$($login.msg)" -ForegroundColor Red
    exit 1
}
$headers = @{ Authorization = "Bearer $($login.data.access_token)" }

# 3) 逐个打热路径接口（顺序按页面加载顺序，先重后轻）
$paths = @(
    '/fe/admin/sys/menu/user/1',       # 菜单权限：登录后第一个请求
    '/system/user/settings',           # 用户设置
    '/admin/formDesign/treeData',      # 表单树
    '/admin/formDesign/findFormList',  # 表单列表
    '/hr/employee/list?pageNum=1&pageSize=10', # 花名册（冷态首次 1.7s，见阶段 20）
    '/hr/dept/list',                   # 部门树
    '/hr/post/list',                   # 岗位列表
    '/monitor/slow/self-check'         # 慢接口自检
)

$rows = foreach ($path in $paths) {
    $sw = [Diagnostics.Stopwatch]::StartNew()
    try {
        $null = Invoke-RestMethod -Uri "$BaseUrl$path" -Headers $headers -TimeoutSec 60
        [pscustomobject]@{ Path = $path; Ms = [int]$sw.ElapsedMilliseconds; Ok = $true }
    } catch {
        [pscustomobject]@{ Path = $path; Ms = [int]$sw.ElapsedMilliseconds; Ok = $false }
    }
}

$rows | Format-Table -AutoSize
Write-Host "预热完成，以上耗时是「冷态第一次」，再点一次就会降到热态。" -ForegroundColor Green
