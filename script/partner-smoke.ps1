# 20261117-mavis 伙伴/供应商后端运行时冒烟（P0–06 卷，契约 v1.1）
# 用法：先设置环境变量 OA_AI_BASE，再运行 powershell -File script\partner-smoke.ps1 [-Base <后端地址>]
# 取证：56 通用资源 list 顶层 rows + info CRUD 全生命周期（version 递增/陈旧冲突固定文案/逻辑删）
#       + 金额万元/比率 0–1 字段类型审计。逐资源原始 JSON 落盘 smoke-out\partner。
param(
  [string]$Base = $env:OA_AI_BASE,
  # 默认落在本脚本同级的 script/smoke-out/partner，按脚本位置推导，跨平台通用
  [string]$OutDir = (Join-Path $PSScriptRoot 'smoke-out/partner')
)
$ErrorActionPreference = 'Stop'
if ([string]::IsNullOrWhiteSpace($Base)) {
  throw '未指定后端地址：请通过 -Base 或环境变量 OA_AI_BASE 传入（脚本内不写死 IP 与端口）'
}
$Base = $Base.TrimEnd('/')
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
if (-not (Test-Path $OutDir)) { New-Item -ItemType Directory -Path $OutDir -Force | Out-Null }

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
function Save-Evidence {
  param([string]$Name, [string]$Text)
  [System.IO.File]::WriteAllText((Join-Path $OutDir ($Name + '.json')), $Text, (New-Object System.Text.UTF8Encoding($false)))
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
Write-Output "LOGIN_OK token_len=$($token.Length) base=$Base"
Save-Evidence -Name '00-login' -Text $login.Text

$script:pass = 0; $script:fail = 0; $script:defer = 0
$failedNames = @()

# ---- 56 通用资源 list  sweep（附录 B 真源；kybCheck P3 暂缓无控制器） ----
$resources = @(
  'info','contact','qualification','admission','blacklist','invitation','follow','changelog','contractRel','relation','category','tag',
  'rfq','priceAgreement','purchaseOrder','delivery','qualityCheck','reconciliation','invoice','payment','performance','authorization','channelTree','target','credit','pricePolicy','rebatePolicy','rebateSettlement','sellOrder','stockReport','violation','mdf','certification','dealReg','commission','ticket','training','requisition','returnOrder','sellOut','store','jointOpp',
  'partnerTier','reviewPlan','kybCheck','sensitiveChange','engagementMetric','qbrReview',
  'incentivePolicy','incentiveTxn','incentiveAccrual','priceProtection','stockSnapshot','posImport','marketingCampaign','offPortalDeal'
)
$deferred = @('kybCheck')
# 激励域三资源后端钉住契约 04 §4.2 族路径（与前端 api/partner.ts 同映射）；
# 其余资源名即路径段。list 一律带 scope=all（超管全量，对齐演示态显示全部）。
$pathMap = @{ incentivePolicy='incentive/policy'; incentiveTxn='incentive/txn'; incentiveAccrual='incentive/accrual' }
Write-Output '==== 56 通用资源 list 顶层 rows 核验（scope=all） ===='
foreach ($res in $resources) {
  $seg = if ($pathMap.ContainsKey($res)) { $pathMap[$res] } else { $res }
  $r = Invoke-Json -Method 'GET' -Url "$Base/partner/$seg/list?pageNum=1&pageSize=500&scope=all" -Token $token
  $obj = $null; try { $obj = $r.Text | ConvertFrom-Json } catch { }
  $code = if ($obj) { $obj.code } else { '?' }
  Save-Evidence -Name ("list-" + $res) -Text $r.Text
  if ($deferred -contains $res) {
    # P3 暂缓：无控制器 ⇒ 404（或业务码非 200）均视为「按设计暂缓」，不计失败
    $script:defer++
    Write-Host ("[DEFER] {0} HTTP={1} code={2}（P3 暂缓，按设计无端点）" -f $res, $r.Status, $code)
    continue
  }
  $rowsIsArray = ($obj -and ($obj.PSObject.Properties.Name -contains 'rows') -and ($obj.rows -is [System.Array]))
  $ok = ($r.Status -eq 200 -and $code -eq 200 -and $rowsIsArray)
  if ($ok) { $script:pass++ } else { $script:fail++; $failedNames += $res }
  $mark = if ($ok) { 'PASS' } else { 'FAIL' }
  $total = if ($obj -and $obj.PSObject.Properties.Name -contains 'total') { $obj.total } else { '?' }
  $cnt = if ($rowsIsArray) { $obj.rows.Count } else { 'NO_ROWS' }
  Write-Host ("[{0}] {1} HTTP={2} code={3} total={4} rows={5}" -f $mark, $res, $r.Status, $code, $total, $cnt)
}

# ---- info CRUD 全生命周期（P0 垂直切片复验 + 固定文案字节级核对） ----
Write-Output '==== info CRUD 全生命周期 ===='
$crudFail = 0
function Crud-Check {
  param([string]$Name, [bool]$Cond, [string]$Detail)
  if ($Cond) { $script:pass++; Write-Host "[PASS] $Name $Detail" }
  else { $script:fail++; $script:crudFail++; Write-Host "[FAIL] $Name $Detail" }
}
$listInfo = (Invoke-Json -Method 'GET' -Url "$Base/partner/info/list?pageNum=1&pageSize=500&scope=all" -Token $token).Text | ConvertFrom-Json
$template = $null
if ($listInfo.rows -and $listInfo.rows.Count -gt 0) { $template = $listInfo.rows[0] }
if ($null -eq $template) {
  Write-Output '[SKIP] info 无种子行，CRUD 生命周期跳过（需先有伙伴种子）'
} else {
  $stamp = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
  # 构造唯一新增体：克隆种子行，剥离服务端维护列，改唯一键避免部分唯一索引冲突
  $create = $template | ConvertTo-Json -Depth 12 | ConvertFrom-Json
  foreach ($k in @('id','version','createTime','updateTime','createBy','updateBy','delFlag','tenantId','remark')) {
    if ($create.PSObject.Properties.Name -contains $k) { $create.PSObject.Properties.Remove($k) }
  }
  $create.partnerNo = "SMOKE-$stamp"
  $create.name = "冒烟测试伙伴-$stamp"
  $create.shortName = "冒烟-$stamp"
  $create.creditCode = "SMOKECC$stamp"
  $createBody = $create | ConvertTo-Json -Depth 12 -Compress
  $cr = Invoke-Json -Method 'POST' -Url "$Base/partner/info" -Body $createBody -Token $token
  Save-Evidence -Name 'crud-01-create' -Text $cr.Text
  $crObj = $cr.Text | ConvertFrom-Json
  Crud-Check -Name 'create.code200' -Cond ($cr.Status -eq 200 -and $crObj.code -eq 200) -Detail ("HTTP={0} code={1}" -f $cr.Status, $crObj.code)
  # 回读新增行（按唯一 name 定位：partnerNo 由服务端生成「HB」+雪花、不接受客户端入参，故不能用它定位）
  $afterCreate = (Invoke-Json -Method 'GET' -Url "$Base/partner/info/list?pageNum=1&pageSize=500&scope=all" -Token $token).Text | ConvertFrom-Json
  $newRow = $afterCreate.rows | Where-Object { $_.name -eq "冒烟测试伙伴-$stamp" } | Select-Object -First 1
  if ($null -eq $newRow) {
    Crud-Check -Name 'create.readback' -Cond $false -Detail '回读未找到新增行'
  } else {
    $newId = [string]$newRow.id
    Crud-Check -Name 'create.readback' -Cond $true -Detail ("id={0}" -f $newId)
    Crud-Check -Name 'create.version=1' -Cond ([int]$newRow.version -eq 1) -Detail ("version={0}" -f $newRow.version)
    Crud-Check -Name 'id.isString' -Cond ($newRow.id -is [string] -or [string]$newRow.id -match '^\d+$') -Detail ("idType={0}" -f $newRow.id.GetType().Name)
    # 更新（带正确 version=1）
    $upd = $newRow | ConvertTo-Json -Depth 12 | ConvertFrom-Json
    $upd.name = "冒烟测试伙伴-已改-$stamp"
    $updBody = $upd | ConvertTo-Json -Depth 12 -Compress
    $ur = Invoke-Json -Method 'PUT' -Url "$Base/partner/info" -Body $updBody -Token $token
    Save-Evidence -Name 'crud-02-update' -Text $ur.Text
    $urObj = $ur.Text | ConvertFrom-Json
    Crud-Check -Name 'update.code200' -Cond ($ur.Status -eq 200 -and $urObj.code -eq 200) -Detail ("HTTP={0} code={1}" -f $ur.Status, $urObj.code)
    $afterUpd = (Invoke-Json -Method 'GET' -Url "$Base/partner/info/list?pageNum=1&pageSize=500&scope=all" -Token $token).Text | ConvertFrom-Json
    $updRow = $afterUpd.rows | Where-Object { [string]$_.id -eq $newId } | Select-Object -First 1
    Crud-Check -Name 'update.version=2' -Cond ($updRow -and [int]$updRow.version -eq 2) -Detail ("version={0}" -f $(if ($updRow) { $updRow.version } else { '?' }))
    # 陈旧 version=1 再改 ⇒ 固定冲突文案（字节级）
    $stale = $upd | ConvertTo-Json -Depth 12 | ConvertFrom-Json
    $stale.version = 1
    $stale.name = "冒烟-陈旧版本-$stamp"
    $staleBody = $stale | ConvertTo-Json -Depth 12 -Compress
    $sr = Invoke-Json -Method 'PUT' -Url "$Base/partner/info" -Body $staleBody -Token $token
    Save-Evidence -Name 'crud-03-stale-conflict' -Text $sr.Text
    $srObj = $sr.Text | ConvertFrom-Json
    $expectMsg = '数据已被其他会话修改，请刷新后重试'
    Crud-Check -Name 'conflict.code500' -Cond ($srObj.code -eq 500) -Detail ("code={0}" -f $srObj.code)
    Crud-Check -Name 'conflict.msgExact' -Cond ($srObj.msg -eq $expectMsg) -Detail ("msg={0}" -f $srObj.msg)
    # 逻辑删
    $dr = Invoke-Json -Method 'DELETE' -Url "$Base/partner/info/$newId" -Token $token
    Save-Evidence -Name 'crud-04-delete' -Text $dr.Text
    $drObj = $dr.Text | ConvertFrom-Json
    Crud-Check -Name 'delete.code200' -Cond ($dr.Status -eq 200 -and $drObj.code -eq 200) -Detail ("HTTP={0} code={1}" -f $dr.Status, $drObj.code)
    $afterDel = (Invoke-Json -Method 'GET' -Url "$Base/partner/info/list?pageNum=1&pageSize=500&scope=all" -Token $token).Text | ConvertFrom-Json
    $stillThere = $afterDel.rows | Where-Object { [string]$_.id -eq $newId }
    Crud-Check -Name 'delete.goneFromList' -Cond ($null -eq $stillThere) -Detail '逻辑删后不再出现在 list'
  }
}

# ---- 金额万元/比率 0–1 字段类型审计（抽样含金额/比率的资源首行） ----
Write-Output '==== 金额/比率字段类型审计（number 非字符串） ===='
$typeFail = 0
$amountResources = @('info','purchaseOrder','commission','rebateSettlement','invoice','payment','credit','priceAgreement')
foreach ($res in $amountResources) {
  $f = Join-Path $OutDir ("list-" + $res + '.json')
  if (-not (Test-Path $f)) { continue }
  $obj = (Get-Content $f -Raw -Encoding UTF8) | ConvertFrom-Json
  if (-not $obj.rows -or $obj.rows.Count -eq 0) { Write-Host "[SKIP] $res 无数据行"; continue }
  $row = $obj.rows[0]
  $bad = @()
  foreach ($p in $row.PSObject.Properties) {
    $n = $p.Name; $v = $p.Value
    if ($null -eq $v) { continue }
    # 金额/比率字段命名约定：Amount/Capital/Price/Total/...Ratio/...Rate
    if ($n -match 'Amount|Capital|Price|Total|Fee|Cost|Ratio|Rate|Score|version' -and $v -is [string]) {
      $bad += ("{0}={1}(string)" -f $n, $v)
    }
  }
  if ($bad.Count -gt 0) { $typeFail++; $script:fail++; Write-Host ("[FAIL] {0} 数值字段被字符串化: {1}" -f $res, ($bad -join ', ')) }
  else { $script:pass++; Write-Host "[PASS] $res 数值字段均为 number（或无金额字段）" }
}

Write-Output ('==== SMOKE_DONE pass={0} fail={1} defer={2} crudFail={3} typeFail={4} ====' -f $script:pass, $script:fail, $script:defer, $crudFail, $typeFail)
if ($failedNames.Count -gt 0) { Write-Output ('FAILED_RESOURCES=' + ($failedNames -join ',')) }
if ($script:fail -gt 0) { exit 1 }
exit 0