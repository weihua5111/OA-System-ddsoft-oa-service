# scope root-cause probe (ASCII output, no BOM needed)
# Confirms: blank scope -> mine -> owner_id=admin(1); seed owner_id=NULL -> empty.
# scope=all (superadmin) -> full view. Prints total/rows per scope variant.
param([string]$Base = $env:OA_AI_BASE)
$ErrorActionPreference = 'Stop'
if ([string]::IsNullOrWhiteSpace($Base)) {
  throw 'Backend base URL is required: pass -Base or set env OA_AI_BASE (no hardcoded IP/port in scripts).'
}
$Base = $Base.TrimEnd('/')
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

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

# 注意：admin/admin123 为本地/演示默认账号，仅用于本机冒烟；生产必须修改管理员默认密码，勿沿用 admin123。
$loginBody = '{"clientId":"e5cd7e4891bf95d1d19206ce24a7b32e","grantType":"password","tenantId":"000000","username":"admin","password":"admin123"}'
$login = Invoke-Json -Method 'POST' -Url "$Base/auth/login" -Body $loginBody
$loginObj = $login.Text | ConvertFrom-Json
if ($login.Status -ne 200 -or $loginObj.code -ne 200) { Write-Output "LOGIN_FAIL $($login.Text)"; exit 1 }
$token = $loginObj.data.access_token
Write-Output "LOGIN_OK token_len=$($token.Length)"

function Probe {
  param([string]$Res, [string]$Scope)
  $q = "$Base/partner/$Res/list?pageNum=1&pageSize=500"
  if ($Scope -ne '') { $q += "&scope=$Scope" }
  $r = Invoke-Json -Method 'GET' -Url $q -Token $token
  $obj = $null; try { $obj = $r.Text | ConvertFrom-Json } catch { }
  $total = '?'; $cnt = '?'; $code = '?'
  if ($obj) {
    $code = $obj.code
    if ($obj.PSObject.Properties.Name -contains 'total') { $total = $obj.total }
    if ($obj.rows -is [System.Array]) { $cnt = $obj.rows.Count }
  }
  $label = if ($Scope -eq '') { '(no-scope)' } else { $Scope }
  Write-Output ("{0,-16} scope={1,-10} HTTP={2} code={3} total={4} rows={5}" -f $Res, $label, $r.Status, $code, $total, $cnt)
}

Write-Output '==== info across scopes (root-cause test) ===='
Probe -Res 'info' -Scope ''
Probe -Res 'info' -Scope 'all'
Probe -Res 'info' -Scope 'mine'
Probe -Res 'info' -Scope 'dept'

Write-Output '==== sub-resources: no-scope vs all ===='
foreach ($res in @('contact','qualification','admission','follow','contractRel','purchaseOrder','commission','rebateSettlement')) {
  Probe -Res $res -Scope ''
  Probe -Res $res -Scope 'all'
}

Write-Output '==== incentive family path check (frontend generic vs backend family) ===='
foreach ($p in @('incentivePolicy','incentive/policy','incentiveTxn','incentive/txn','incentiveAccrual','incentive/accrual')) {
  $r = Invoke-Json -Method 'GET' -Url "$Base/partner/$p/list?pageNum=1&pageSize=500&scope=all" -Token $token
  $obj = $null; try { $obj = $r.Text | ConvertFrom-Json } catch { }
  $code = if ($obj) { $obj.code } else { '?' }
  $total = if ($obj -and $obj.PSObject.Properties.Name -contains 'total') { $obj.total } else { '?' }
  Write-Output ("path=/partner/{0,-22} HTTP={1} code={2} total={3}" -f $p, $r.Status, $code, $total)
}
Write-Output 'PROBE_DONE'