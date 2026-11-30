# 20261115-chenweihua 指标监测后端 B5 SSE 实时通道冒烟（鉴权/非法key/帧格式/心跳/数值类型/轮询一致性）
# 用法：powershell -NoProfile -ExecutionPolicy Bypass -File script\indicator-smoke-b5.ps1 [-Base http://localhost:18083]
# 契约依据：前端 stream.ts parseFrame 直接把 data: 行 JSON 当 payload，RealtimePanel.applyPayload
#           只认 RealtimeItem[] 或 {list:[]} ⇒ data 行必须直接是数组，不得包 {type,key,payload,at} 外壳。
# 只读冒烟：不写库，无残留数据。
param(
  [string]$Base = 'http://localhost:18083',
  [string]$OutDir = 'D:\dev\oa-service\script\smoke-out'
)
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
if (-not (Test-Path $OutDir)) { New-Item -ItemType Directory -Path $OutDir | Out-Null }

function Invoke-Json {
  param([string]$Method, [string]$Url, [string]$Body, [string]$Token)
  $headers = @{}
  if ($Token) { $headers['Authorization'] = "Bearer $Token" }
  $params = @{ Uri = $Url; Method = $Method; UseBasicParsing = $true; TimeoutSec = 30; Headers = $headers }
  if ($Body) {
    $params['Body'] = [System.Text.Encoding]::UTF8.GetBytes($Body)
    $params['ContentType'] = 'application/json; charset=utf-8'
  }
  try {
    $resp = Invoke-WebRequest @params
    $text = [System.Text.Encoding]::UTF8.GetString($resp.RawContentStream.ToArray())
    return @{ Status = [int]$resp.StatusCode; Text = $text }
  } catch [System.Net.WebException] {
    $r = $_.Exception.Response
    if ($null -eq $r) { throw }
    $sr = New-Object System.IO.StreamReader($r.GetResponseStream(), [System.Text.Encoding]::UTF8)
    $text = $sr.ReadToEnd(); $sr.Close()
    return @{ Status = [int]$r.StatusCode; Text = $text }
  }
}

# 短超时探针：SSE 端点若误返 200 长连接，Invoke-WebRequest 会缓冲到超时，
# 这里把超时/无响应归一成 Status=-1，避免整条脚本被挂起或抛断。
function Probe-Status {
  param([string]$Url, [string]$Token)
  $headers = @{}
  if ($Token) { $headers['Authorization'] = "Bearer $Token" }
  try {
    $resp = Invoke-WebRequest -Uri $Url -Method 'GET' -UseBasicParsing -TimeoutSec 8 -Headers $headers
    return @{ Status = [int]$resp.StatusCode; Text = [System.Text.Encoding]::UTF8.GetString($resp.RawContentStream.ToArray()) }
  } catch [System.Net.WebException] {
    $r = $_.Exception.Response
    if ($null -eq $r) { return @{ Status = -1; Text = $_.Exception.Message } }
    $sr = New-Object System.IO.StreamReader($r.GetResponseStream(), [System.Text.Encoding]::UTF8)
    $text = $sr.ReadToEnd(); $sr.Close()
    return @{ Status = [int]$r.StatusCode; Text = $text }
  }
}

# ---- 登录 ----
# 注意：admin/admin123 为本地/演示默认账号，仅用于本机冒烟；生产必须修改管理员默认密码，勿沿用 admin123。
$loginBody = '{"clientId":"e5cd7e4891bf95d1d19206ce24a7b32e","grantType":"password","tenantId":"000000","username":"admin","password":"admin123"}'
$login = Invoke-Json -Method 'POST' -Url "$Base/auth/login" -Body $loginBody
$loginObj = $login.Text | ConvertFrom-Json
if ($login.Status -ne 200 -or $loginObj.code -ne 200) {
  Write-Output "LOGIN_FAIL status=$($login.Status) body=$($login.Text)"
  exit 1
}
$token = $loginObj.data.access_token
Write-Output "LOGIN_OK token_len=$($token.Length)"

$script:fail = 0
$script:caseNo = 0
function Assert-Case {
  param([string]$Name, [bool]$Ok, [string]$Detail)
  $script:caseNo++
  if (-not $Ok) { $script:fail++ }
  $mark = if ($Ok) { 'PASS' } else { 'FAIL' }
  Write-Host ("[{0}] {1:D2} {2} {3}" -f $mark, $script:caseNo, $Name, $Detail)
}

# ============ 01 鉴权：无 token 必须 401 ============
$r = Probe-Status -Url "$Base/api/realtime/stream?key=realtime"
Assert-Case 'sse-no-token-401' ($r.Status -eq 401) "HTTP=$($r.Status)"

# ============ 02 非法订阅键：必须 400 ============
$r = Probe-Status -Url "$Base/api/realtime/stream?key=nope" -Token $token
Assert-Case 'sse-bad-key-400' ($r.Status -eq 400) "HTTP=$($r.Status) body=$($r.Text)"

# ============ 03 主流：200 + text/event-stream，读 24 秒取证 ============
# 期望窗口内：首帧立即 + 每 5s 值推送（≥3 帧）+ 20s 心跳注释行（≥1 次）
$buf = ''
$ctype = ''
$httpOk = $false
$err = ''
try {
  $req = [System.Net.HttpWebRequest]::Create("$Base/api/realtime/stream?key=realtime")
  $req.Method = 'GET'
  $req.Headers.Add('Authorization', "Bearer $token")
  $req.Accept = 'text/event-stream'
  $req.Timeout = 15000
  $req.ReadWriteTimeout = 30000
  $resp = $req.GetResponse()
  $ctype = $resp.ContentType
  $httpOk = ([int]$resp.StatusCode -eq 200)
  $sr = New-Object System.IO.StreamReader($resp.GetResponseStream(), [System.Text.Encoding]::UTF8)
  $deadline = (Get-Date).AddSeconds(24)
  while ((Get-Date) -lt $deadline) {
    $ch = $sr.Read()
    if ($ch -lt 0) { break }
    $buf += [char]$ch
  }
  $sr.Close()
  $resp.Close()
} catch {
  $err = $_.Exception.Message
}
[System.IO.File]::WriteAllText((Join-Path $OutDir 'b5-stream-raw.txt'), $buf, (New-Object System.Text.UTF8Encoding($false)))
Assert-Case 'sse-http-200-eventstream' ($httpOk -and $ctype -match 'text/event-stream') "ctype=$ctype err=$err bytes=$($buf.Length)"

# ---- 断帧：data 帧与心跳分开统计 ----
$frames = $buf -split "\r\n\r\n|\n\n"
$dataFrames = @()
$pings = 0
foreach ($f in $frames) {
  $lines = $f -split "\r\n|\n"
  $dataLines = @($lines | Where-Object { $_.StartsWith('data:') } | ForEach-Object { $_.Substring(5).Trim() })
  if ($dataLines.Count -gt 0) { $dataFrames += ,($dataLines -join '') }
  if (@($lines | Where-Object { $_ -match '^:\s*ping' }).Count -gt 0) { $pings++ }
}
Assert-Case 'sse-value-frames-ge3' ($dataFrames.Count -ge 3) "dataFrames=$($dataFrames.Count) pings=$pings"
Assert-Case 'sse-heartbeat-ping' ($pings -ge 1) "pings=$pings"

# ---- 载荷形状：每帧都必须是 RealtimeItem[]（直接数组，不是 {type,key,payload,at} 外壳） ----
$allArray = $true
$firstItems = @()
foreach ($df in $dataFrames) {
  if (-not $df.TrimStart().StartsWith('[')) { $allArray = $false; continue }
  try {
    $parsed = $df | ConvertFrom-Json
    if ($firstItems.Count -eq 0) { $firstItems = @($parsed) }
  } catch { $allArray = $false }
}
Assert-Case 'sse-payload-direct-array' ($allArray -and $dataFrames.Count -gt 0 -and $firstItems.Count -gt 0) "allArray=$allArray items=$($firstItems.Count)"

# ---- 字段与数值类型：value/yoy 必须是 number（全局 Number→String 不得波及 SSE），curve 24 点 ----
$shapeOk = $false
$numOk = $false
$curveOk = $false
if ($firstItems.Count -gt 0) {
  $it = $firstItems[0]
  $shapeOk = ($it.id -and $it.name -and $it.unit -and ($null -ne $it.value) -and ($null -ne $it.yoy) -and ($null -ne $it.curve))
  $numOk = (($it.value -isnot [string]) -and ($it.yoy -isnot [string]))
  $curveArr = @($it.curve)
  $curveOk = ($curveArr.Count -eq 24)
  foreach ($c in $curveArr) { if ($c -is [string]) { $curveOk = $false } }
}
Assert-Case 'sse-item-fields' $shapeOk "first=$($firstItems[0].id)/$($firstItems[0].name)"
Assert-Case 'sse-value-yoy-number' $numOk "value=$($firstItems[0].value) yoy=$($firstItems[0].yoy)"
Assert-Case 'sse-curve-24-numbers' $curveOk "curveCount=$(@($firstItems[0].curve).Count)"

# ============ 04 与轮询兜底端点一致性（同库同口径） ============
$poll = Invoke-Json -Method 'GET' -Url "$Base/api/realtime/values" -Token $token
$pollObj = $poll.Text | ConvertFrom-Json
$pollRows = @($pollObj.data)
$pollIds = (@($pollRows | ForEach-Object { $_.id }) | Sort-Object) -join ','
$sseIds = (@($firstItems | ForEach-Object { $_.id }) | Sort-Object) -join ','
$idsEqual = ($pollIds -eq $sseIds)
$valEqual = $true
foreach ($p in $pollRows) {
  $s = @($firstItems | Where-Object { $_.id -eq $p.id })
  if ($s.Count -eq 0 -or [double]$s[0].value -ne [double]$p.value) { $valEqual = $false }
}
Assert-Case 'sse-vs-poll-consistent' ($idsEqual -and $valEqual) "pollIds=$pollIds sseIds=$sseIds"

Write-Output "B5_SMOKE_DONE cases=$($script:caseNo) fail=$($script:fail)"
if ($script:fail -gt 0) { exit 1 } else { exit 0 }