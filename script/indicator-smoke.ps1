# 20261115-chenweihua 指标监测后端冒烟自测（B1+B2+B3，后续批次追加端点）
# 用法：powershell -File script\indicator-smoke.ps1 [-Base http://localhost:8083]
param(
  [string]$Base = 'http://localhost:8083',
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
function Run-Case {
  param([string]$Prefix, [string]$Name, [string]$Path, [int]$Expect = 200, [switch]$NoAuth)
  $tk = $token
  if ($NoAuth) { $tk = $null }
  $r = Invoke-Json -Method 'GET' -Url ($Base + $Path) -Token $tk
  $obj = $null
  try { $obj = $r.Text | ConvertFrom-Json } catch { }
  $code = if ($obj) { $obj.code } else { '?' }
  $ok = ($r.Status -eq $Expect)
  if ($ok -and $Expect -eq 200 -and $obj -and $obj.code -ne 200) { $ok = $false }
  if (-not $ok) { $script:fail++ }
  $mark = if ($ok) { 'PASS' } else { 'FAIL' }
  $summary = ''
  if ($obj -and $obj.data) {
    $d = $obj.data
    if ($d.PSObject.Properties['list']) { $summary = "total=$($d.total) list=$($d.list.Count)" }
    elseif ($d.PSObject.Properties['nodes']) { $summary = "nodes=$($d.nodes.Count) edges=$($d.edges.Count)" }
    elseif ($d -is [System.Array]) { $summary = "count=$($d.Count)" }
    else {
      $json = ($d | ConvertTo-Json -Depth 6 -Compress)
      if ($json.Length -gt 200) { $json = $json.Substring(0, 200) + '...' }
      $summary = $json
    }
  }
  Write-Host ("[{0}] {1} HTTP={2} code={3} {4}" -f $mark, $Name, $r.Status, $code, $summary)
  [System.IO.File]::WriteAllText((Join-Path $OutDir ($Prefix + '-' + $Name + '.json')), $r.Text, (New-Object System.Text.UTF8Encoding($false)))
  return $obj
}

# ---- B1 ----
Run-Case -Prefix 'b1' -Name 'health' -Path '/api/health' -NoAuth | Out-Null
Run-Case -Prefix 'b1' -Name 'indicators' -Path '/api/indicators' | Out-Null
Run-Case -Prefix 'b1' -Name 'detail-I01' -Path '/api/indicators/I01' | Out-Null
Run-Case -Prefix 'b1' -Name 'series-I01' -Path '/api/indicators/I01/series' | Out-Null
Run-Case -Prefix 'b1' -Name 'units-I01' -Path '/api/indicators/I01/units' | Out-Null
Run-Case -Prefix 'b1' -Name 'compose-I01' -Path '/api/indicators/I01/compose' | Out-Null
Run-Case -Prefix 'b1' -Name 'orgs' -Path '/api/meta/orgs' | Out-Null
Run-Case -Prefix 'b1' -Name 'detail-404' -Path '/api/indicators/NOPE' -Expect 404 | Out-Null

# ---- B1 units 下钻：取组织树第一个省的 id ----
$orgsObj = (Get-Content (Join-Path $OutDir 'b1-orgs.json') -Raw -Encoding UTF8) | ConvertFrom-Json
$provinceId = $null
foreach ($n in $orgsObj.data) {
  if ($n.children -and $n.children.Count -gt 0) { $provinceId = $n.children[0].id; break }
}
if ($provinceId) {
  Run-Case -Prefix 'b1' -Name "units-drill-$provinceId" -Path "/api/indicators/I01/units?unitId=$provinceId" | Out-Null
} else {
  Write-Output '[SKIP] units-drill 未找到省级节点'
}

# ---- B2 ----
Run-Case -Prefix 'b2' -Name 'grain-I01' -Path '/api/indicators/I01/grain' | Out-Null
Run-Case -Prefix 'b2' -Name 'grain-I01-quarter' -Path ('/api/indicators/I01/grain?grain=' + [uri]::EscapeDataString('季')) | Out-Null
Run-Case -Prefix 'b2' -Name 'semantics-I01' -Path '/api/indicators/I01/semantics' | Out-Null
$calObj = Run-Case -Prefix 'b2' -Name 'calibers-I01' -Path '/api/indicators/I01/calibers'
if ($calObj -and $calObj.data -and $calObj.data.Count -gt 0) {
  $cid = [uri]::EscapeDataString($calObj.data[0].name)
  Run-Case -Prefix 'b2' -Name 'versions-I01' -Path "/api/indicators/I01/calibers/$cid/versions" | Out-Null
}
Run-Case -Prefix 'b2' -Name 'relations-I01' -Path '/api/indicators/I01/relations' | Out-Null
Run-Case -Prefix 'b2' -Name 'factors-I01' -Path '/api/indicators/I01/factors' | Out-Null
Run-Case -Prefix 'b2' -Name 'rootcause-I01' -Path '/api/indicators/I01/root-cause' | Out-Null
Run-Case -Prefix 'b2' -Name 'lineage-I01' -Path '/api/lineage/I01' | Out-Null
Run-Case -Prefix 'b2' -Name 'lineage-I26' -Path '/api/lineage/I26' | Out-Null
Run-Case -Prefix 'b2' -Name 'impact-I01' -Path '/api/lineage/I01/impact' | Out-Null
Run-Case -Prefix 'b2' -Name 'unit-conversions' -Path '/api/meta/unit-conversions' | Out-Null
Run-Case -Prefix 'b2' -Name 'semantics-404' -Path '/api/indicators/NOPE/semantics' -Expect 404 | Out-Null

# ---- B3 治理读 ----
Run-Case -Prefix 'b3' -Name 'alert-rules' -Path '/api/alert/rules' | Out-Null
Run-Case -Prefix 'b3' -Name 'rule-templates' -Path '/api/alert/rule-templates' | Out-Null
Run-Case -Prefix 'b3' -Name 'alert-results' -Path '/api/alert/results' | Out-Null
Run-Case -Prefix 'b3' -Name 'alert-results-filter-warn' -Path '/api/alert/results?level=warn' | Out-Null
Run-Case -Prefix 'b3' -Name 'alert-silences' -Path '/api/alert/silences' | Out-Null
Run-Case -Prefix 'b3' -Name 'alert-inhibitions' -Path '/api/alert/inhibitions' | Out-Null
Run-Case -Prefix 'b3' -Name 'alert-routes' -Path '/api/alert/routes' | Out-Null
Run-Case -Prefix 'b3' -Name 'alert-meta' -Path '/api/alert/meta' | Out-Null
Run-Case -Prefix 'b3' -Name 'quality-summary' -Path '/api/quality/summary' | Out-Null
Run-Case -Prefix 'b3' -Name 'quality-issues' -Path '/api/quality/issues' | Out-Null
Run-Case -Prefix 'b3' -Name 'quality-rules' -Path '/api/quality/rules' | Out-Null
Run-Case -Prefix 'b3' -Name 'tickets' -Path '/api/tickets' | Out-Null
Run-Case -Prefix 'b3' -Name 'supervision' -Path '/api/supervision/tasks' | Out-Null
Run-Case -Prefix 'b3' -Name 'assess-scores' -Path '/api/assess/scores' | Out-Null
Run-Case -Prefix 'b3' -Name 'assess-benchmark' -Path '/api/assess/benchmark' | Out-Null
Run-Case -Prefix 'b3' -Name 'scenes' -Path '/api/scenes' | Out-Null
Run-Case -Prefix 'b3' -Name 'realtime' -Path '/api/realtime/values' | Out-Null
Run-Case -Prefix 'b3' -Name 'ops-ingest' -Path '/api/ops/ingest' | Out-Null
Run-Case -Prefix 'b3' -Name 'ops-trace' -Path '/api/ops/trace' | Out-Null
Run-Case -Prefix 'b3' -Name 'meta-users' -Path '/api/meta/users' | Out-Null
Run-Case -Prefix 'b3' -Name 'meta-logs' -Path '/api/meta/logs' | Out-Null
Run-Case -Prefix 'b3' -Name 'notify-channels' -Path '/api/meta/notify-channels' | Out-Null
Run-Case -Prefix 'b3' -Name 'home-summary' -Path '/api/home/summary' | Out-Null
Run-Case -Prefix 'b3' -Name 'notices' -Path '/api/notices' | Out-Null
Run-Case -Prefix 'b3' -Name 'todos' -Path '/api/todos' | Out-Null
Run-Case -Prefix 'b3' -Name 'subscriptions' -Path '/api/subscriptions' | Out-Null
Run-Case -Prefix 'b3' -Name 'targets' -Path '/api/targets' | Out-Null

# ---- B3 分页/排序（演示层口径：先过滤→排序→分页；不传分页返回全量） ----
Run-Case -Prefix 'b3' -Name 'alert-rules-paged' -Path '/api/alert/rules?page=1&pageSize=5' | Out-Null
Run-Case -Prefix 'b3' -Name 'alert-results-paged' -Path '/api/alert/results?page=2&pageSize=10' | Out-Null
Run-Case -Prefix 'b3' -Name 'alert-results-sort' -Path '/api/alert/results?sort=cycle&order=desc&page=1&pageSize=10' | Out-Null
Run-Case -Prefix 'b3' -Name 'quality-issues-paged' -Path '/api/quality/issues?page=1&pageSize=10' | Out-Null
Run-Case -Prefix 'b3' -Name 'tickets-paged' -Path '/api/tickets?page=1&pageSize=5' | Out-Null

Write-Output ("SMOKE_DONE fail={0}" -f $script:fail)
if ($script:fail -gt 0) { exit 1 }
