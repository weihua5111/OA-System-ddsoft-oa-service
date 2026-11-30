# 20261115-chenweihua 指标监测后端 B4 写端点冒烟（21 端点＋校验/状态机/审计/缓存失效）
# 用法：powershell -NoProfile -ExecutionPolicy Bypass -File script\indicator-smoke-b4.ps1 [-Base http://localhost:18083]
# 注意：写冒烟会在库里留下可识别的「B4冒烟」残留数据（规则/静默/工单/订阅等），新建指标用例末尾自删除。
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
# 运行戳：规则唯一键含 scene、静默按时间窗判重叠，二者无删除端点，
# 用每跑唯一的 scene/时间窗避免重跑撞既有残留（首跑净库与重跑结果一致）。
$runStamp = Get-Date -Format 'yyyyMMddHHmmss'
function Run-Case {
  param([string]$Name, [string]$Method, [string]$Path, [string]$Body, [int]$Expect = 200, [string]$MustContain)
  $script:caseNo++
  $r = Invoke-Json -Method $Method -Url ($Base + $Path) -Body $Body -Token $token
  $script:lastText = $r.Text
  $obj = $null
  try { $obj = $r.Text | ConvertFrom-Json } catch { }
  $code = if ($obj) { $obj.code } else { '?' }
  $ok = ($r.Status -eq $Expect)
  if ($ok -and $Expect -eq 200 -and $obj -and $obj.code -ne 200) { $ok = $false }
  if ($ok -and $MustContain -and ($r.Text -notmatch [regex]::Escape($MustContain))) { $ok = $false }
  if (-not $ok) { $script:fail++ }
  $mark = if ($ok) { 'PASS' } else { 'FAIL' }
  $snippet = $r.Text
  if ($snippet.Length -gt 220) { $snippet = $snippet.Substring(0, 220) + '...' }
  Write-Host ("[{0}] {1:D2} {2} {3} HTTP={4} code={5} {6}" -f $mark, $script:caseNo, $Method, $Name, $r.Status, $code, $snippet)
  [System.IO.File]::WriteAllText((Join-Path $OutDir ("b4-{0:D2}-{1}.json" -f $script:caseNo, ($Name -replace '[^\w\-]', '_'))), $r.Text, (New-Object System.Text.UTF8Encoding($false)))
  return $obj
}

# ============ 指标域（8 端点） ============
$createBody = '{"data":{"code":"SMOKE_B4","name":"B4冒烟指标","domain":"管制","unit":"%","kind":"rate","dir":1,"dept":"运监中心"}}'
$created = Run-Case -Name 'indicator-create' -Method 'POST' -Path '/api/indicators' -Body $createBody
$newId = $created.data.id
if (-not $newId) { Write-Output 'FATAL: 新建指标未返回 id，后续用例无法继续'; exit 1 }
Write-Output "NEW_INDICATOR_ID=$newId"

Run-Case -Name 'indicator-create-dup-code' -Method 'POST' -Path '/api/indicators' -Body $createBody -Expect 409 -MustContain '指标编码已存在' | Out-Null
Run-Case -Name 'indicator-create-missing-name' -Method 'POST' -Path '/api/indicators' -Body '{"data":{"code":"SMOKE_B4_X","unit":"%","kind":"rate"}}' -Expect 400 | Out-Null
Run-Case -Name 'indicator-create-bad-target' -Method 'POST' -Path '/api/indicators' -Body '{"data":{"code":"SMOKE_B4_Y","name":"目标非法","unit":"%","kind":"rate","target":0}}' -Expect 400 | Out-Null

$detail = Run-Case -Name 'indicator-readback' -Method 'GET' -Path "/api/indicators/$newId" -MustContain 'PLT-SMOKE_B4'
if ($detail.data.calibers[0].isDefault -ne $true) { $script:fail++; Write-Output '[FAIL] 新建默认口径 isDefault 应为 true' }

Run-Case -Name 'indicator-update' -Method 'PUT' -Path "/api/indicators/$newId" -Body ('{"id":"' + $newId + '","data":{"name":"B4冒烟指标改","target":88.5}}') | Out-Null
Run-Case -Name 'indicator-update-readback' -Method 'GET' -Path "/api/indicators/$newId" -MustContain 'B4冒烟指标改' | Out-Null
$i01 = Run-Case -Name 'i01-detail-for-code' -Method 'GET' -Path '/api/indicators/I01'
$i01Code = $i01.data.code
Run-Case -Name 'indicator-update-dup-code' -Method 'PUT' -Path "/api/indicators/$newId" -Body ('{"data":{"code":"' + $i01Code + '"}}') -Expect 409 | Out-Null

Run-Case -Name 'indicator-toggle-off' -Method 'PUT' -Path "/api/indicators/$newId/status" -Body '{}' -MustContain '停用' | Out-Null
Run-Case -Name 'indicator-toggle-on' -Method 'PUT' -Path "/api/indicators/$newId/status" -Body '{}' -MustContain '启用' | Out-Null
Run-Case -Name 'hint-save' -Method 'PUT' -Path "/api/indicators/$newId/hint" -Body '{"text":"B4冒烟提示语"}' -MustContain '"ok":true' | Out-Null

# 缓存失效验证：先读序列落缓存 → 改目标 → 再读序列 yearRate 必须变化
$seriesBefore = Run-Case -Name 'series-before-target' -Method 'GET' -Path "/api/indicators/$newId/series"
Run-Case -Name 'target-save' -Method 'PUT' -Path "/api/targets/$newId" -Body '{"target":200,"plan":[10,20,30,40,50,60,70,80,90,100,110,120]}' | Out-Null
Run-Case -Name 'target-save-bad-plan' -Method 'PUT' -Path "/api/targets/$newId" -Body '{"target":200,"plan":[1,2,3]}' -Expect 400 | Out-Null
Run-Case -Name 'target-save-bad-target' -Method 'PUT' -Path "/api/targets/$newId" -Body '{"target":-1}' -Expect 400 | Out-Null
$seriesAfter = Run-Case -Name 'series-after-target' -Method 'GET' -Path "/api/indicators/$newId/series"
# 率指标 plan 恒为目标值（derive.ts seriesData 规则）：88.5→200 即证明缓存失效生效；
# 月度计划的持久化另用 targets 行验证（targets 返回库存 plan 原值）
$planOk = ($seriesAfter.data.plan[11] -eq 200)
if (-not $planOk) { $script:fail++; Write-Output '[FAIL] 缓存失效后率指标 plan[11] 应为新目标 200（写后读到了旧缓存？）' }
$targetsAll = Run-Case -Name 'targets-readback-plan' -Method 'GET' -Path '/api/targets'
$planSaved = $null
foreach ($t in $targetsAll.data) { if ($t.indicatorId -eq $newId) { $planSaved = $t.plan } }
if (-not $planSaved -or $planSaved[11] -ne 120) { $script:fail++; Write-Output '[FAIL] targets 行应持久化月度计划 plan[11]=120' }

Run-Case -Name 'caliber-save-update' -Method 'POST' -Path "/api/indicators/$newId/calibers" -Body '{"caliber":{"name":"默认口径","note":"B4更新备注"}}' | Out-Null
Run-Case -Name 'caliber-save-new' -Method 'POST' -Path "/api/indicators/$newId/calibers" -Body '{"caliber":{"name":"B4冒烟口径","additive":"semi"}}' | Out-Null
$cals = Run-Case -Name 'calibers-readback' -Method 'GET' -Path "/api/indicators/$newId/calibers" -MustContain 'B4更新备注'
$versions = Run-Case -Name 'caliber-versions' -Method 'GET' -Path ("/api/indicators/$newId/calibers/" + [uri]::EscapeDataString('默认口径') + "/versions") -MustContain 'v1.1'

$relBody = '{"relation":{"type":"关联","targetId":"I01","targetName":"B4关联目标","note":"B4冒烟关系"}}'
$relSaved = Run-Case -Name 'relation-save' -Method 'POST' -Path "/api/indicators/$newId/relations" -Body $relBody
$rels = Run-Case -Name 'relations-readback' -Method 'GET' -Path "/api/indicators/$newId/relations" -MustContain 'B4冒烟关系'
$relId = $null
foreach ($x in $rels.data) { if ($x.note -eq 'B4冒烟关系') { $relId = $x.id } }
if ($relId) {
  Run-Case -Name 'relation-remove' -Method 'POST' -Path "/api/indicators/$newId/relations" -Body ('{"relation":{"id":"' + $relId + '"},"remove":true}') | Out-Null
  Run-Case -Name 'relations-after-remove' -Method 'GET' -Path "/api/indicators/$newId/relations" | Out-Null
} else { $script:fail++; Write-Output '[FAIL] 未找到新建关系 id' }

Run-Case -Name 'indicator-delete-referenced' -Method 'DELETE' -Path '/api/indicators/I01' -Body '{"id":"I01"}' -Expect 409 -MustContain '不允许物理删除' | Out-Null
Run-Case -Name 'indicator-delete' -Method 'DELETE' -Path "/api/indicators/$newId" -Body ('{"id":"' + $newId + '"}') | Out-Null
Run-Case -Name 'indicator-delete-readback-404' -Method 'GET' -Path "/api/indicators/$newId" -Expect 404 | Out-Null

# ============ 治理域（5 端点） ============
$ruleBody = '{"rule":{"indicatorId":"I01","caliber":"默认口径","scene":"B4冒烟场景' + $runStamp + '","level":"warn","effective":"2026-01-01","cycle":"月","levels":3,"thresholds":{"good":1,"normal":2,"watch":3,"warn":4}}}'
$ruleSaved = Run-Case -Name 'rule-save' -Method 'POST' -Path '/api/alert/rules' -Body $ruleBody
$ruleId = $ruleSaved.data.id
Run-Case -Name 'rule-save-dup' -Method 'POST' -Path '/api/alert/rules' -Body $ruleBody -Expect 409 -MustContain '违反规则唯一性' | Out-Null
Run-Case -Name 'rule-save-bad-levels' -Method 'POST' -Path '/api/alert/rules' -Body '{"rule":{"indicatorId":"I01","caliber":"默认口径","scene":"B4另一场景","level":"warn","effective":"2026-01-01","cycle":"月","levels":5}}' -Expect 400 | Out-Null
Run-Case -Name 'rule-toggle' -Method 'PUT' -Path "/api/alert/rules/$ruleId/status" -Body '{}' | Out-Null
Run-Case -Name 'rule-toggle-404' -Method 'PUT' -Path '/api/alert/rules/NOPE/status' -Body '{}' -Expect 404 | Out-Null

# 静默时间窗取唯一未来区间（2040 起，远离早期 2030 残留行），窗长 1 分钟。
# 为什么秒偏移×2 映射到分钟：from/to 精度到分钟且重叠判定含边界等号，相邻分钟窗会判重叠；
# 每秒墙钟映射 2 分钟调度，1 分钟窗之间留 1 分钟间隙，紧邻复跑（≥1 秒间隔）也不撞窗。
$silOffset = [int]((Get-Date) - [datetime]'2026-01-01').TotalSeconds * 2
$silFrom = ([datetime]'2040-01-01 00:00').AddMinutes($silOffset)
$silFromStr = $silFrom.ToString('yyyy-MM-dd HH:mm')
$silToStr = $silFrom.AddMinutes(1).ToString('yyyy-MM-dd HH:mm')
$silOverlapFrom = $silFrom.ToString('yyyy-MM-dd HH:mm')
$silOverlapTo = $silFrom.AddMinutes(2).ToString('yyyy-MM-dd HH:mm')
$silBody = '{"silence":{"name":"B4冒烟静默' + $runStamp + '","scope":"全部","reason":"冒烟","from":"' + $silFromStr + '","to":"' + $silToStr + '","enabled":true}}'
Run-Case -Name 'silence-save' -Method 'POST' -Path '/api/alert/silences' -Body $silBody | Out-Null
Run-Case -Name 'silence-save-overlap' -Method 'POST' -Path '/api/alert/silences' -Body ('{"silence":{"name":"B4重叠静默' + $runStamp + '","scope":"全部","from":"' + $silOverlapFrom + '","to":"' + $silOverlapTo + '","enabled":true}}') -Expect 409 -MustContain '时间重叠' | Out-Null
Run-Case -Name 'silence-save-bad-format' -Method 'POST' -Path '/api/alert/silences' -Body '{"silence":{"name":"B4格式错误","from":"2026/12/01","to":"2026-12-02 00:00","enabled":true}}' -Expect 400 | Out-Null
Run-Case -Name 'silence-save-bad-order' -Method 'POST' -Path '/api/alert/silences' -Body '{"silence":{"name":"B4顺序错误","from":"2026-12-02 00:00","to":"2026-12-01 00:00","enabled":true}}' -Expect 400 | Out-Null

Run-Case -Name 'inhibition-save-empty-scope' -Method 'POST' -Path '/api/alert/inhibitions' -Body '{"inhibition":{"name":"B4抑制","source":"HQ","target":"GD","scope":""}}' -Expect 400 -MustContain '抑制范围不得为空' | Out-Null
Run-Case -Name 'inhibition-save' -Method 'POST' -Path '/api/alert/inhibitions' -Body '{"inhibition":{"name":"B4冒烟抑制","source":"HQ","target":"GD","scope":"B4冒烟范围","reason":"冒烟","enabled":true}}' | Out-Null

Run-Case -Name 'route-save-bad-channel' -Method 'POST' -Path '/api/alert/routes' -Body '{"route":{"level":"warn","scope":"全部","receivers":["张明"],"channel":"email","enabled":true}}' -Expect 400 -MustContain '通知渠道不可用' | Out-Null
Run-Case -Name 'route-save' -Method 'POST' -Path '/api/alert/routes' -Body '{"route":{"level":"warn","scope":"全部","receivers":["张明"],"channel":"inbox","enabled":true}}' | Out-Null

# ============ 运营域（8 端点） ============
$ticketBody = '{"data":{"type":"预警处置","indicatorId":"I01","indicatorName":"B4工单指标","unitId":"GD","unitName":"广东","title":"B4冒烟工单","initiator":"张明","level":"warn"}}'
$ticketSaved = Run-Case -Name 'ticket-create' -Method 'POST' -Path '/api/tickets' -Body $ticketBody -MustContain 'WO2026'
$ticketId = $ticketSaved.data.id
Run-Case -Name 'ticket-action-approve' -Method 'POST' -Path "/api/tickets/$ticketId/action" -Body '{"action":"approve"}' -MustContain '处理中' | Out-Null
Run-Case -Name 'ticket-action-approve-again-409' -Method 'POST' -Path "/api/tickets/$ticketId/action" -Body '{"action":"approve"}' -Expect 409 | Out-Null
Run-Case -Name 'ticket-action-feedback' -Method 'POST' -Path "/api/tickets/$ticketId/action" -Body '{"action":"feedback","remark":"B4已处理"}' | Out-Null
Run-Case -Name 'ticket-action-confirm' -Method 'POST' -Path "/api/tickets/$ticketId/action" -Body '{"action":"confirm"}' -MustContain '处理完成' | Out-Null
Run-Case -Name 'ticket-action-confirm-again-409' -Method 'POST' -Path "/api/tickets/$ticketId/action" -Body '{"action":"confirm"}' -Expect 409 | Out-Null
Run-Case -Name 'ticket-action-unknown-400' -Method 'POST' -Path "/api/tickets/$ticketId/action" -Body '{"action":"delay"}' -Expect 400 | Out-Null
Run-Case -Name 'ticket-action-404' -Method 'POST' -Path '/api/tickets/NOPE/action' -Body '{"action":"approve"}' -Expect 404 | Out-Null

# return 路径：第二张工单 approve→feedback→return→再 feedback→confirm
$ticket2 = Run-Case -Name 'ticket-create-2' -Method 'POST' -Path '/api/tickets' -Body $ticketBody
$ticket2Id = $ticket2.data.id
Run-Case -Name 'ticket2-approve' -Method 'POST' -Path "/api/tickets/$ticket2Id/action" -Body '{"action":"approve"}' | Out-Null
Run-Case -Name 'ticket2-feedback' -Method 'POST' -Path "/api/tickets/$ticket2Id/action" -Body '{"action":"feedback"}' | Out-Null
Run-Case -Name 'ticket2-return' -Method 'POST' -Path "/api/tickets/$ticket2Id/action" -Body '{"action":"return"}' -MustContain '处理中' | Out-Null
Run-Case -Name 'ticket2-feedback-again' -Method 'POST' -Path "/api/tickets/$ticket2Id/action" -Body '{"action":"feedback","remark":"B4二次处理"}' | Out-Null
Run-Case -Name 'ticket2-confirm' -Method 'POST' -Path "/api/tickets/$ticket2Id/action" -Body '{"action":"confirm"}' -MustContain '处理完成' | Out-Null

$supList = Run-Case -Name 'supervision-list' -Method 'GET' -Path '/api/supervision/tasks'
$supId = $supList.data.list[0].id
$supBefore = $supList.data.list[0].urged
Run-Case -Name 'supervision-urge' -Method 'POST' -Path "/api/supervision/tasks/$supId/action" -Body '{"action":"urge"}' | Out-Null
$supAfter = Run-Case -Name 'supervision-readback' -Method 'GET' -Path '/api/supervision/tasks'
$urgedNow = $null
foreach ($s in $supAfter.data.list) { if ($s.id -eq $supId) { $urgedNow = $s.urged } }
if ($urgedNow -ne ($supBefore + 1)) { $script:fail++; Write-Output "[FAIL] 催办次数应为 $($supBefore + 1)，实际 $urgedNow" }
Run-Case -Name 'supervision-complete' -Method 'POST' -Path "/api/supervision/tasks/$supId/action" -Body '{"action":"complete"}' | Out-Null
Run-Case -Name 'supervision-404' -Method 'POST' -Path '/api/supervision/tasks/NOPE/action' -Body '{"action":"urge"}' -Expect 404 | Out-Null
Run-Case -Name 'supervision-unknown-400' -Method 'POST' -Path "/api/supervision/tasks/$supId/action" -Body '{"action":"nope"}' -Expect 400 | Out-Null

$assessList = Run-Case -Name 'assess-list' -Method 'GET' -Path '/api/assess/scores'
$assessUnit = $assessList.data[0].unitId
Run-Case -Name 'assess-score-save' -Method 'POST' -Path '/api/assess/scores' -Body ('{"unitId":"' + $assessUnit + '","score":95.5,"remark":"B4冒烟评分"}') | Out-Null
$assessAfter = Run-Case -Name 'assess-readback' -Method 'GET' -Path '/api/assess/scores' -MustContain '95.5'
Run-Case -Name 'assess-score-out-of-range' -Method 'POST' -Path '/api/assess/scores' -Body ('{"unitId":"' + $assessUnit + '","score":101}') -Expect 400 | Out-Null
Run-Case -Name 'assess-score-404' -Method 'POST' -Path '/api/assess/scores' -Body '{"unitId":"NOPE","score":50}' -Expect 404 | Out-Null

$sceneList = Run-Case -Name 'scene-list' -Method 'GET' -Path '/api/scenes'
$sceneId = $sceneList.data[0].id
Run-Case -Name 'scene-follow-on' -Method 'POST' -Path "/api/scenes/$sceneId/follow" -Body '{"followed":true}' | Out-Null
$sceneAfter = Run-Case -Name 'scene-readback-on' -Method 'GET' -Path '/api/scenes'
$followedNow = $null
foreach ($s in $sceneAfter.data) { if ($s.id -eq $sceneId) { $followedNow = $s.followed } }
if ($followedNow -ne $true) { $script:fail++; Write-Output '[FAIL] 关注后 followed 应为 true' }
Run-Case -Name 'scene-follow-off' -Method 'POST' -Path "/api/scenes/$sceneId/follow" -Body '{"followed":false}' | Out-Null
Run-Case -Name 'scene-follow-404' -Method 'POST' -Path '/api/scenes/NOPE/follow' -Body '{"followed":true}' -Expect 404 | Out-Null

$fav1 = Run-Case -Name 'favorite-toggle-on' -Method 'POST' -Path '/api/favorites' -Body '{"id":"I01"}' -MustContain 'I01'
$fav2 = Run-Case -Name 'favorite-toggle-off' -Method 'POST' -Path '/api/favorites' -Body '{"id":"I01"}'
if ($fav2.data.favorites -contains 'I01') { $script:fail++; Write-Output '[FAIL] 取消收藏后列表不应含 I01' }

$subBody = '{"subscription":{"name":"B4冒烟订阅","targetType":"指标","targetId":"I01","targetName":"B4订阅目标","condition":"灯色转 warn","frequency":"每日","channels":["inbox"],"receivers":["张明"],"enabled":true}}'
$sub1 = Run-Case -Name 'subscription-save' -Method 'POST' -Path '/api/subscriptions' -Body $subBody
$subId = $sub1.data.id
$sub2 = Run-Case -Name 'subscription-save-overwrite' -Method 'POST' -Path '/api/subscriptions' -Body $subBody
if ($sub2.data.id -ne $subId) { $script:fail++; Write-Output '[FAIL] 同目标重复订阅应覆盖保留原 id' }
Run-Case -Name 'subscription-toggle' -Method 'PUT' -Path "/api/subscriptions/$subId/status" -Body '{}' | Out-Null
$subList = Run-Case -Name 'subscriptions-readback' -Method 'GET' -Path '/api/subscriptions'
$enabledNow = $null
foreach ($s in $subList.data) { if ($s.id -eq $subId) { $enabledNow = $s.enabled } }
if ($enabledNow -ne $false) { $script:fail++; Write-Output '[FAIL] 订阅启停取反后 enabled 应为 false' }
Run-Case -Name 'subscription-toggle-404' -Method 'PUT' -Path '/api/subscriptions/NOPE/status' -Body '{}' -Expect 404 | Out-Null
Run-Case -Name 'subscription-save-bad-type' -Method 'POST' -Path '/api/subscriptions' -Body '{"subscription":{"name":"B4非法类型","targetType":"indicator","targetId":"I01","enabled":true}}' -Expect 400 -MustContain '订阅目标类型' | Out-Null

# ============ 审计留痕 ============
$logs = Run-Case -Name 'audit-logs' -Method 'GET' -Path '/api/meta/logs' -MustContain '新建指标'
# Run-Case 返回解析后的 JSON 对象（无 .Text），原始报文用 $script:lastText 判定
foreach ($action in '工单流转', '保存预警规则', '收藏指标', '保存订阅') {
  if ($script:lastText -notmatch [regex]::Escape($action)) { $script:fail++; Write-Output "[FAIL] 审计日志缺少动作：$action" }
}

Write-Output ''
Write-Output ("B4_SMOKE_DONE cases={0} fail={1}" -f $script:caseNo, $script:fail)
if ($script:fail -gt 0) { exit 1 }
exit 0