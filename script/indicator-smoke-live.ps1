# 20261115-chenweihua 指标监测后端「实时接入」冒烟（采集 upsert→轮询/SSE 反映、首页快照刷新、动态今日、校验/鉴权/审计）
# 20261115-chenweihua 审计整改回归扩展：L1 yoy 舍入进位带、L2 空白名、M1 批量 upsert、L4 嵌套校验、
#   §7.5 health 三依赖、M3 坏 JSON/缺必填参数真实 400。
# 用法：powershell -NoProfile -ExecutionPolicy Bypass -File script\indicator-smoke-live.ps1 [-Base http://localhost:18083]
# 写冒烟：会写 ind_realtime / ind_home_stat / ind_ops_log。脚本自带恢复——
#   RT01/RT02 与首页快照（含嵌套 deptStats/unitIngest）在 finally 中还原为冒烟前原值；
#   插入路径取证会新增 2 条临时实时值 RT_LIVE_TMP / RT_LIVE_B3（明确命名的冒烟产物）。
# 契约依据：实时值采集 POST /api/realtime/ingest {items:RealtimeItem[]}；首页刷新 POST /api/home/stat {stat:HomeSummary}。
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

function Probe-Status {
  param([string]$Url, [string]$Token, [string]$Method = 'GET', [string]$Body)
  $headers = @{}
  if ($Token) { $headers['Authorization'] = "Bearer $Token" }
  $params = @{ Uri = $Url; Method = $Method; UseBasicParsing = $true; TimeoutSec = 12; Headers = $headers }
  if ($Body) {
    $params['Body'] = [System.Text.Encoding]::UTF8.GetBytes($Body)
    $params['ContentType'] = 'application/json; charset=utf-8'
  }
  try {
    $resp = Invoke-WebRequest @params
    return @{ Status = [int]$resp.StatusCode; Text = [System.Text.Encoding]::UTF8.GetString($resp.RawContentStream.ToArray()) }
  } catch [System.Net.WebException] {
    $r = $_.Exception.Response
    if ($null -eq $r) { return @{ Status = -1; Text = $_.Exception.Message } }
    $sr = New-Object System.IO.StreamReader($r.GetResponseStream(), [System.Text.Encoding]::UTF8)
    $text = $sr.ReadToEnd(); $sr.Close()
    return @{ Status = [int]$r.StatusCode; Text = $text }
  }
}

# 读 SSE N 秒，返回 data 帧解析后的数组列表（每帧是 RealtimeItem[]）
function Read-SseFrames {
  param([string]$Url, [string]$Token, [int]$Seconds)
  $buf = ''
  try {
    $req = [System.Net.HttpWebRequest]::Create($Url)
    $req.Method = 'GET'
    $req.Headers.Add('Authorization', "Bearer $Token")
    $req.Accept = 'text/event-stream'
    $req.Timeout = 15000
    $req.ReadWriteTimeout = ($Seconds + 5) * 1000
    $resp = $req.GetResponse()
    $sr = New-Object System.IO.StreamReader($resp.GetResponseStream(), [System.Text.Encoding]::UTF8)
    $deadline = (Get-Date).AddSeconds($Seconds)
    while ((Get-Date) -lt $deadline) {
      $ch = $sr.Read()
      if ($ch -lt 0) { break }
      $buf += [char]$ch
    }
    $sr.Close(); $resp.Close()
  } catch { }
  $frames = $buf -split "\r\n\r\n|\n\n"
  # 20261115-chenweihua 用 List[object] 逐帧 Add，避免 `,@()`＋`+=` 把帧数组多套一层导致 .value 成员枚举成数组
  $out = New-Object System.Collections.Generic.List[object]
  foreach ($f in $frames) {
    $lines = $f -split "\r\n|\n"
    $dataLines = @($lines | Where-Object { $_.StartsWith('data:') } | ForEach-Object { $_.Substring(5).Trim() })
    if ($dataLines.Count -gt 0) {
      $json = ($dataLines -join '')
      if ($json.TrimStart().StartsWith('[')) {
        try { $out.Add(@($json | ConvertFrom-Json)) } catch { }
      }
    }
  }
  return ,$out.ToArray()
}

function Near { param([double]$A, [double]$B) return ([math]::Abs($A - $B) -lt 0.001) }

# ---- 登录 ----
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

# ---- 冒烟前基线（用于 finally 恢复）----
$poll0 = (Invoke-Json -Method 'GET' -Url "$Base/api/realtime/values" -Token $token).Text | ConvertFrom-Json
$rt01Orig = @($poll0.data | Where-Object { $_.id -eq 'RT01' })[0]
$rt02Orig = @($poll0.data | Where-Object { $_.id -eq 'RT02' })[0]
$home0 = (Invoke-Json -Method 'GET' -Url "$Base/api/home/summary" -Token $token).Text | ConvertFrom-Json
$homeOrig = $home0.data
$testVal = 777.7777
$curve24 = @(1..24 | ForEach-Object { 7.7 })

function Restore-All {
  # 20261115-chenweihua 批量用例会改 RT02，恢复清单两条一起还原（不带 name＝保留原名）
  $restoreItems = @()
  if ($null -ne $rt01Orig) {
    $restoreItems += @{ id = 'RT01'; value = [double]$rt01Orig.value; yoy = [double]$rt01Orig.yoy; curve = @($rt01Orig.curve) }
  }
  if ($null -ne $rt02Orig) {
    $restoreItems += @{ id = 'RT02'; value = [double]$rt02Orig.value; yoy = [double]$rt02Orig.yoy; curve = @($rt02Orig.curve) }
  }
  if ($restoreItems.Count -gt 0) {
    $body = @{ items = $restoreItems } | ConvertTo-Json -Depth 6
    Invoke-Json -Method 'POST' -Url "$Base/api/realtime/ingest" -Body $body -Token $token | Out-Null
  }
  if ($null -ne $homeOrig) {
    # 20261115-chenweihua 嵌套 deptStats/unitIngest 一并还原（合法嵌套用例会整体重写快照）
    $stat = @{
      total = [int]$homeOrig.total; ingested = [int]$homeOrig.ingested
      direct = [int]$homeOrig.direct; manual = [int]$homeOrig.manual; monitored = [int]$homeOrig.monitored
      deptStats = $homeOrig.deptStats; unitIngest = $homeOrig.unitIngest
    }
    $body = @{ stat = $stat } | ConvertTo-Json -Depth 8
    Invoke-Json -Method 'POST' -Url "$Base/api/home/stat" -Body $body -Token $token | Out-Null
  }
}

try {
  # ============ 鉴权：无 token 必须 401 ============
  $r = Probe-Status -Url "$Base/api/realtime/ingest" -Method 'POST' -Body '{"items":[{"id":"RT01","value":1}]}'
  Assert-Case 'ingest-no-token-401' ($r.Status -eq 401) "HTTP=$($r.Status)"
  $r = Probe-Status -Url "$Base/api/home/stat" -Method 'POST' -Body '{"stat":{"total":1,"ingested":1}}'
  Assert-Case 'home-stat-no-token-401' ($r.Status -eq 401) "HTTP=$($r.Status)"

  # ============ 采集校验（均不写库）============
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/realtime/ingest" -Body '{"items":[]}' -Token $token
  Assert-Case 'ingest-empty-400' ($r.Status -eq 400) "HTTP=$($r.Status) body=$($r.Text)"
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/realtime/ingest" -Body '{"items":[{"id":"RT01"}]}' -Token $token
  Assert-Case 'ingest-missing-value-400' ($r.Status -eq 400) "HTTP=$($r.Status)"
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/realtime/ingest" -Body '{"items":[{"id":"RT_NEW_NONAME","value":1}]}' -Token $token
  Assert-Case 'ingest-new-id-no-name-400' ($r.Status -eq 400) "HTTP=$($r.Status)"
  $badCurve = @{ items = @(@{ id = 'RT01'; value = 1; curve = @(1, 2, 3) }) } | ConvertTo-Json -Depth 6
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/realtime/ingest" -Body $badCurve -Token $token
  Assert-Case 'ingest-curve-length-400' ($r.Status -eq 400) "HTTP=$($r.Status)"
  $dup = @{ items = @(@{ id = 'RT01'; value = 1 }, @{ id = 'RT01'; value = 2 }) } | ConvertTo-Json -Depth 6
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/realtime/ingest" -Body $dup -Token $token
  Assert-Case 'ingest-duplicate-id-400' ($r.Status -eq 400) "HTTP=$($r.Status)"
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/realtime/ingest" -Body '{"items":[{"id":"RT01","value":1e15}]}' -Token $token
  Assert-Case 'ingest-value-range-400' ($r.Status -eq 400) "HTTP=$($r.Status)"
  $big = @{ items = @(1..501 | ForEach-Object { @{ id = "RT_BIG_$_"; value = 1 } }) } | ConvertTo-Json -Depth 6
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/realtime/ingest" -Body $big -Token $token
  Assert-Case 'ingest-oversize-batch-400' ($r.Status -eq 400) "HTTP=$($r.Status)"

  # ============ 采集更新 RT01 → 轮询反映 ============
  $item = @{ id = 'RT01'; value = $testVal; yoy = 5.5; curve = $curve24 }
  $body = @{ items = @($item) } | ConvertTo-Json -Depth 6
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/realtime/ingest" -Body $body -Token $token
  $obj = $r.Text | ConvertFrom-Json
  Assert-Case 'ingest-update-ok' ($r.Status -eq 200 -and $obj.code -eq 200 -and $obj.data.count -eq 1) "HTTP=$($r.Status) count=$($obj.data.count)"
  $poll1 = (Invoke-Json -Method 'GET' -Url "$Base/api/realtime/values" -Token $token).Text | ConvertFrom-Json
  $rt01Now = @($poll1.data | Where-Object { $_.id -eq 'RT01' })[0]
  Assert-Case 'ingest-poll-reflects' (Near ([double]$rt01Now.value) $testVal) "pollValue=$($rt01Now.value) expect=$testVal"

  # ============ 采集更新 → SSE 同源反映（首帧立即读库 + 5s 推送）============
  $frames = Read-SseFrames -Url "$Base/api/realtime/stream?key=realtime" -Token $token -Seconds 7
  $sseReflect = $false
  foreach ($fr in $frames) {
    foreach ($it in @($fr)) {
      if ($it.id -eq 'RT01') {
        $v = $it.value
        if ($v -is [array]) { $v = $v[0] }
        if ($null -ne $v -and (Near ([double]$v) $testVal)) { $sseReflect = $true }
      }
    }
  }
  Assert-Case 'ingest-sse-reflects' $sseReflect "frames=$($frames.Count)"

  # ============ 采集插入路径（新增 id 带名称）→ 轮询可见 ============
  $newItem = @{ id = 'RT_LIVE_TMP'; name = '采集冒烟临时项'; unit = '个'; value = 42.42; yoy = 1.1; curve = @(1..24 | ForEach-Object { 1.0 }) }
  $body = @{ items = @($newItem) } | ConvertTo-Json -Depth 6
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/realtime/ingest" -Body $body -Token $token
  $obj = $r.Text | ConvertFrom-Json
  Assert-Case 'ingest-insert-ok' ($r.Status -eq 200 -and $obj.code -eq 200 -and $obj.data.count -eq 1) "HTTP=$($r.Status)"
  $poll2 = (Invoke-Json -Method 'GET' -Url "$Base/api/realtime/values" -Token $token).Text | ConvertFrom-Json
  $tmp = @($poll2.data | Where-Object { $_.id -eq 'RT_LIVE_TMP' })
  Assert-Case 'ingest-insert-visible' ($tmp.Count -eq 1 -and $tmp[0].name -eq '采集冒烟临时项' -and (Near ([double]$tmp[0].value) 42.42)) "name=$($tmp[0].name) value=$($tmp[0].value)"

  # ============ 审计整改 L1：yoy 舍入进位带边界（numeric(9,4)）============
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/realtime/ingest" -Body '{"items":[{"id":"RT01","value":1,"yoy":100000}]}' -Token $token
  Assert-Case 'ingest-yoy-1e5-400' ($r.Status -eq 400) "HTTP=$($r.Status)"
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/realtime/ingest" -Body '{"items":[{"id":"RT01","value":1,"yoy":99999.99995}]}' -Token $token
  Assert-Case 'ingest-yoy-rounding-band-400' ($r.Status -eq 400) "HTTP=$($r.Status)"
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/realtime/ingest" -Body '{"items":[{"id":"RT01","value":1,"yoy":99999.9999}]}' -Token $token
  $obj = $r.Text | ConvertFrom-Json
  Assert-Case 'ingest-yoy-limit-ok' ($r.Status -eq 200 -and $obj.code -eq 200) "HTTP=$($r.Status) body=$($r.Text)"

  # ============ 审计整改 L2：更新不得用空白名清空既有名称 ============
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/realtime/ingest" -Body '{"items":[{"id":"RT01","value":1,"name":""}]}' -Token $token
  Assert-Case 'ingest-blank-name-400' ($r.Status -eq 400) "HTTP=$($r.Status)"

  # ============ 审计整改 M1：批量 upsert（2 更新＋1 新增）一次提交、轮询反映 ============
  $batch = @{ items = @(
    @{ id = 'RT01'; value = 333.3333 },
    @{ id = 'RT02'; value = 444.4444 },
    @{ id = 'RT_LIVE_B3'; name = '采集冒烟批量项'; unit = '个'; value = 55.55 }
  ) } | ConvertTo-Json -Depth 6
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/realtime/ingest" -Body $batch -Token $token
  $obj = $r.Text | ConvertFrom-Json
  Assert-Case 'ingest-batch-ok' ($r.Status -eq 200 -and $obj.code -eq 200 -and $obj.data.count -eq 3) "HTTP=$($r.Status) count=$($obj.data.count)"
  $pollB = (Invoke-Json -Method 'GET' -Url "$Base/api/realtime/values" -Token $token).Text | ConvertFrom-Json
  $rt01B = @($pollB.data | Where-Object { $_.id -eq 'RT01' })[0]
  $rt02B = @($pollB.data | Where-Object { $_.id -eq 'RT02' })[0]
  $b3 = @($pollB.data | Where-Object { $_.id -eq 'RT_LIVE_B3' })
  Assert-Case 'ingest-batch-reflects' ((Near ([double]$rt01B.value) 333.3333) -and (Near ([double]$rt02B.value) 444.4444) -and $b3.Count -eq 1 -and $b3[0].name -eq '采集冒烟批量项') "rt01=$($rt01B.value) rt02=$($rt02B.value) b3=$($b3.Count)"

  # ============ 首页快照刷新校验（均不写库）============
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/home/stat" -Body '{}' -Token $token
  Assert-Case 'home-stat-null-400' ($r.Status -eq 400) "HTTP=$($r.Status)"
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/home/stat" -Body '{"stat":{"ingested":1}}' -Token $token
  Assert-Case 'home-stat-missing-total-400' ($r.Status -eq 400) "HTTP=$($r.Status)"
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/home/stat" -Body '{"stat":{"total":10,"ingested":20}}' -Token $token
  Assert-Case 'home-stat-ingested-gt-total-400' ($r.Status -eq 400) "HTTP=$($r.Status)"
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/home/stat" -Body '{"stat":{"total":10,"ingested":5,"monitored":-1}}' -Token $token
  Assert-Case 'home-stat-negative-400' ($r.Status -eq 400) "HTTP=$($r.Status)"

  # ============ 审计整改 L4：嵌套内容校验（均不写库）============
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/home/stat" -Body '{"stat":{"total":10,"ingested":5,"deptStats":[{"dept":"业务指标","warn":-1}]}}' -Token $token
  Assert-Case 'home-dept-negative-400' ($r.Status -eq 400) "HTTP=$($r.Status)"
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/home/stat" -Body '{"stat":{"total":10,"ingested":5,"unitIngest":[{"unitId":"GD","unitName":"广东","total":10,"ingested":11}]}}' -Token $token
  Assert-Case 'home-unit-ingested-gt-total-400' ($r.Status -eq 400) "HTTP=$($r.Status)"
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/home/stat" -Body '{"stat":{"total":100,"ingested":50,"direct":30,"manual":25}}' -Token $token
  Assert-Case 'home-direct-manual-gt-ingested-400' ($r.Status -eq 400) "HTTP=$($r.Status)"

  # ============ 首页快照刷新 → 读侧反映（缓存失效）============
  $newMonitored = [int]$homeOrig.monitored + 1
  $stat = @{ total = [int]$homeOrig.total; ingested = [int]$homeOrig.ingested; direct = [int]$homeOrig.direct; manual = [int]$homeOrig.manual; monitored = $newMonitored }
  $body = @{ stat = $stat } | ConvertTo-Json -Depth 6
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/home/stat" -Body $body -Token $token
  $obj = $r.Text | ConvertFrom-Json
  $rateOk = ($null -ne $obj.data.rate) -and ($obj.data.rate -isnot [string])
  Assert-Case 'home-stat-refresh-ok' ($r.Status -eq 200 -and $obj.code -eq 200 -and $obj.data.monitored -eq $newMonitored -and $obj.data.demoCount -eq 0 -and $rateOk) "HTTP=$($r.Status) monitored=$($obj.data.monitored) rate=$($obj.data.rate)"
  $home1 = (Invoke-Json -Method 'GET' -Url "$Base/api/home/summary" -Token $token).Text | ConvertFrom-Json
  Assert-Case 'home-stat-read-reflects' ($home1.data.monitored -eq $newMonitored) "readMonitored=$($home1.data.monitored) expect=$newMonitored"

  # ============ 审计整改 L4：合法嵌套（种子原值，部门 ingested>monitored 合法口径）刷新＋回读 ============
  $statNested = @{
    total = [int]$homeOrig.total; ingested = [int]$homeOrig.ingested
    direct = [int]$homeOrig.direct; manual = [int]$homeOrig.manual; monitored = [int]$homeOrig.monitored
    deptStats = $homeOrig.deptStats; unitIngest = $homeOrig.unitIngest
  }
  $body = @{ stat = $statNested } | ConvertTo-Json -Depth 8
  $r = Invoke-Json -Method 'POST' -Url "$Base/api/home/stat" -Body $body -Token $token
  Assert-Case 'home-nested-refresh-ok' ($r.Status -eq 200) "HTTP=$($r.Status) body=$($r.Text)"
  $homeN = (Invoke-Json -Method 'GET' -Url "$Base/api/home/summary" -Token $token).Text | ConvertFrom-Json
  $deptOk = (@($homeN.data.deptStats).Count -eq @($homeOrig.deptStats).Count) -and ($homeN.data.deptStats[0].dept -eq $homeOrig.deptStats[0].dept)
  $unitOk = (@($homeN.data.unitIngest).Count -eq @($homeOrig.unitIngest).Count) -and ($homeN.data.unitIngest[0].unitId -eq $homeOrig.unitIngest[0].unitId)
  Assert-Case 'home-nested-read-reflects' ($deptOk -and $unitOk) "dept=$(@($homeN.data.deptStats).Count) unit=$(@($homeN.data.unitIngest).Count)"

  # ============ 动态今日：newToday == 当日发现的质量问题数（真实系统日期）============
  $today = (Get-Date).ToString('yyyy-MM-dd')
  $qs = (Invoke-Json -Method 'GET' -Url "$Base/api/quality/summary" -Token $token).Text | ConvertFrom-Json
  $issues = (Invoke-Json -Method 'GET' -Url "$Base/api/quality/issues" -Token $token).Text | ConvertFrom-Json
  $todayCount = @($issues.data.list | Where-Object { $_.foundAt -eq $today }).Count
  $newTodayIsNum = ($qs.data.newToday -isnot [string])
  Assert-Case 'dynamic-today-matches' ($newTodayIsNum -and [int]$qs.data.newToday -eq $todayCount) "newToday=$($qs.data.newToday) todayCount=$todayCount today=$today"

  # ============ 任务书 §7.5：health 三依赖探活（db/cache/实时通道）============
  $h = Invoke-Json -Method 'GET' -Url "$Base/api/health"
  $ho = $h.Text | ConvertFrom-Json
  Assert-Case 'health-three-deps' ($h.Status -eq 200 -and $ho.data.ok -eq $true -and $ho.data.db -eq 'ok' -and $ho.data.cache -eq 'ok' -and $null -ne $ho.data.realtimeConnections) "HTTP=$($h.Status) db=$($ho.data.db) cache=$($ho.data.cache) conn=$($ho.data.realtimeConnections)"

  # ============ 审计整改 M3：坏 JSON/缺必填参数必须真实 400（非 200+code）============
  $r = Probe-Status -Url "$Base/api/realtime/ingest" -Method 'POST' -Body '{"items":[' -Token $token
  Assert-Case 'bad-json-real-400' ($r.Status -eq 400) "HTTP=$($r.Status)"
  $r = Probe-Status -Url "$Base/api/realtime/stream" -Token $token
  Assert-Case 'stream-missing-key-real-400' ($r.Status -eq 400) "HTTP=$($r.Status)"

  # ============ 审计留痕：采集与刷新均写 ind_ops_log ============
  $logs = (Invoke-Json -Method 'GET' -Url "$Base/api/meta/logs" -Token $token).Text | ConvertFrom-Json
  $hasIngest = @($logs.data | Where-Object { $_.action -eq '实时值采集' }).Count -gt 0
  $hasRefresh = @($logs.data | Where-Object { $_.action -eq '刷新首页统计' }).Count -gt 0
  Assert-Case 'audit-ingest-logged' $hasIngest "ingestLogs=$(@($logs.data | Where-Object { $_.action -eq '实时值采集' }).Count)"
  Assert-Case 'audit-refresh-logged' $hasRefresh "refreshLogs=$(@($logs.data | Where-Object { $_.action -eq '刷新首页统计' }).Count)"
}
finally {
  Restore-All
  $pollR = (Invoke-Json -Method 'GET' -Url "$Base/api/realtime/values" -Token $token).Text | ConvertFrom-Json
  $rt01R = @($pollR.data | Where-Object { $_.id -eq 'RT01' })[0]
  $homeR = (Invoke-Json -Method 'GET' -Url "$Base/api/home/summary" -Token $token).Text | ConvertFrom-Json
  Write-Output ("RESTORE rt01={0} homeMonitored={1}" -f $rt01R.value, $homeR.data.monitored)
}

Write-Output "LIVE_SMOKE_DONE cases=$($script:caseNo) fail=$($script:fail)"
if ($script:fail -gt 0) { exit 1 } else { exit 0 }