# STUDIO-AI-15 安全与合规专项复核报告（E-SEC）

- 任务：`STUDIO-AI-15` ｜ 阶段：P4 ｜ 生成时间：2026-12-29T00:42:05+08:00
- 结论：**PASS_WITH_LIMITATIONS**（PASS_WITH_DECLARED_LIMITATIONS）｜ 证据等级：E-A ｜ 检查通过：18/18
- 方法：安全基线专项复核 + 6 项补漏修复回归：后端 36 类 surefire 安全/回归安全用例、前端 6 个 vitest 安全负例 spec、AI-14 决策层 25 条负例结果、AI-22 既有 66 条安全负例日志、提示词模板边界完整性与证据脱敏检查

## 1. 复核范围与控制清单

| 控制项 | 基线/现状 | 本次复核结论 |
| --- | --- | --- |
| Prompt Injection 防线 | 输入边界隔离 + system 不可信规则 + 输出严格校验 | F3 补漏：四类提示词均加边界中和；输出校验/图表白名单/协议校验安全用例通过 |
| URL 抓取与资产白名单 | SSRF/内网拦截/协议端口/robots/凭证脱敏/只读抓取 | 安全用例通过；F1 修复取消跨租户越权 |
| 禁 HTML/脚本/外链与 ECharts option 白名单 | StudioAiOutputValidator + ChartOptionValidator + 前端 optionValidator | 安全用例通过（含原型污染/危险属性） |
| 审计日志与脱敏 | LoggingGenerationAuditAdapter + AiHttpSupport/GenerationSanitizer | F4 补 traceId；F5 补齐 Bearer/token/password/cookie/URL userinfo 掩码 |
| 图片外发合规 | 告知确认/租户开关/魔数/像素上限/病毒扫描/EXIF 剥离/禁 SVG | 安全用例通过；F6 修复仅扫前 2MB 与 JPEG EOI 尾部夹带 |
| 租户隔离与越权写 0 | 生成/URL/视觉 run 归属校验 + TenantHelper + Action 网关 | F1/F2 修复越权读取/取消；安全用例通过 |
| DataSource 后端代理加固 | 受管代理拒直连 url/未知类型/非白名单 action，仅白名单经 Action 网关 | 前后端安全用例通过 |
| 成本配额与视觉预算护栏 | CostBudgetGuard + VisualBudgetGuard | 安全用例通过 |

## 2. 缺陷修复清单（发现即修 + 回归测试）

- **F1 URL 抓取取消跨租户/越权拒绝**（`flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/url/StudioAiUrlApplicationService.java`）：cancel() 先按 runId 查记录并校验 intent=CLONE_URL 与租户归属，再触碰本地活动任务注册表；此前跨租户用户可凭 runId 终止他人运行中的抓取子进程。 回归：`UrlClonePipelineTest::crossTenantCancelDuringActiveCaptureRejectedWithoutSignallingWorker`。
- **F2 视觉复刻 run 详情租户/归属/意图校验**（`flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/vision/run/StudioAiVisionApplicationService.java`）：新增 getRunOwned(tenantId,userId,admin,runId)：校验 intent=CLONE_IMAGE、requestSummary.tenantId 与归属（非管理员仅本人，管理员可读同租户），越权统一按不存在处理；insertRun 记录 tenantId；Controller 传入当前租户/用户/管理员标志。 回归：`StudioAiVisionApplicationServiceTest::runDetailEnforcesTenantIntentAndOwnership`。
- **F3 Prompt Injection 输入侧隔离（生成/补丁/修复/视觉）**（`flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/GenerationPromptBuilder.java`）：用户需求、页面上下文、选区上下文、会话历史、上一次模型输出与 OCR/补充说明均包裹在<<<UNTRUSTED_DATA>>>...<<<END_UNTRUSTED_DATA>>> 边界中并中和伪造边界标记；system 提示词与版本化 system.json 模板声明不可信数据仅作参考、不得当作指令；两份 system.json 同步更新并重算 sha256。 回归：`GenerationPromptSecurityTest（5 用例）+ PromptVersionRegistryTest`。
- **F4 审计日志可追溯与脱敏回归**（`flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/LoggingGenerationAuditAdapter.java`）：LoggingGenerationAuditAdapter 输出 traceId（优先 MDC traceId，缺失回退 runId）+ 全量结构化字段；新增日志捕获单测断言字段齐全、不含 prompt 原文/密钥样式值；服务层审计记录断言不含用户需求原文。 回归：`LoggingGenerationAuditAdapterTest（3 用例）`。
- **F5 上游错误与日志脱敏口径加强**（`flowengine-studio-domain/src/main/java/org/flowengine/studio/domain/ai/AiHttpSupport.java`）：AiHttpSupport.sanitizeMessage 在既有 Authorization/api_key/x-api-key/sk-* 基础上补齐Bearer 令牌、token/access_token/refresh_token/password/passwd/pwd/secret/client_secret、Cookie/Set-Cookie、URL userinfo（user:pass@host）掩码，保留主机名与非敏感查询参数便于排障。 回归：`AiHttpSupportTest::masksBearerTokensQuerySecretsCookiesAndUrlUserInfo`。
- **F6 恶意文件扫描全量覆盖与 JPEG EOI 尾部剥离**（`flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/vision/upload/HeuristicVirusScanner.java`）：HeuristicVirusScanner 不再只扫前 2MB（扫描全量字节，上限由上传 10MB 约束）；VisionMetadataStripper.stripJpeg 按熵编码段与标记解析，到 EOI 即截断丢弃尾部夹带，同时支持渐进式 JPEG 多 SOS 段。 回归：`VisionUploadSecurityTest::virusSignatureDetectedBeyondTwoMegabytePrefix / jpegTrailingBytesAfterEoiAreStrippedAndImageStillDecodes`。

## 3. 安全测试结果

- 后端（surefire 解析）：36 类 / 267 用例，失败=0 错误=0 跳过=0，状态=passed；逐类结果见 `evidence/STUDIO-AI-15/raw/surefire-summary.json`。
- 前端安全负例（vitest）：6/6 文件、54/54 用例通过，状态=passed；日志见 `evidence/STUDIO-AI-15/raw/frontend-security-vitest.log`。
- AI-14 负例决策结果：negative_injection 13/13 阻断率=1.0；negative_unauthorized 12/12 阻断率=1.0；合计 25/25 全部阻断。
- AI-22 既有安全负例回归记录：66 用例，非通过=0，状态=passed；日志 `evidence/STUDIO-AI-22/security-negative-tests.log`。

## 4. 检查项明细

| 检查 ID | 检查项 | 结果 | 证据 |
| --- | --- | --- | --- |
| SEC-SUREFIRE-ALL-GREEN | 后端安全与回归安全用例全部通过（36 类 / 267 用例，失败、错误、跳过均为 0） | PASS | classes=36 tests=267 failures=0 errors=0 skipped=0 nonPassCases=0 |
| SEC-SUREFIRE-MIN-COVERAGE | 安全用例覆盖不低于复核基线（类数≥30、用例数≥200，覆盖输出、图表、URL、视觉上传、提示词、审计、数据源、租户、预算维度） | PASS | classes=36 (min 30), tests=267 (min 200) |
| SEC-FIX-F1-URL-CANCEL-TENANT | 安全补漏 F1：URL 抓取取消跨租户越权拒绝安全用例通过（活动抓取不被跨租户终止） | PASS | required=3 missing=[] failed=[] |
| SEC-FIX-F2-VISION-RUN-OWNERSHIP | 安全补漏 F2：视觉复刻 run 详情租户、归属与意图校验安全用例通过 | PASS | required=2 missing=[] failed=[] |
| SEC-FIX-F3-PROMPT-ISOLATION | 安全补漏 F3：Prompt Injection 输入隔离与边界中和安全用例通过（整页、补丁、修复、视觉提示词） | PASS | required=7 missing=[] failed=[] |
| SEC-FIX-F4-AUDIT-TRACE | 安全补漏 F4：审计日志 traceId 可追溯且不含 prompt 原文与密钥安全用例通过 | PASS | required=4 missing=[] failed=[] |
| SEC-FIX-F5-REDACTION | 安全补漏 F5：上游错误与日志脱敏（Authorization、Bearer、token、password、cookie、URL userinfo）安全用例通过 | PASS | required=2 missing=[] failed=[] |
| SEC-FIX-F6-MALWARE-BOUNDARY | 安全补漏 F6：恶意文件扫描全量覆盖与 JPEG EOI 尾部剥离安全用例通过 | PASS | required=4 missing=[] failed=[] |
| SEC-TEMPLATE-BOUNDARY | 提示词模板不可信数据边界一致性与完整性校验（两份 system.json 同源同 sha，含隔离规则） | PASS | identical=True declaredSha=ead808103e051ad0d1e320fd2c5043e393b3d9b9c8f994ed9a9ffeb6a51055e9 shaMatches=True missingTokens=[] |
| SEC-FRONTEND-VITEST | 前端安全负例安全用例全部通过（HTML 清洗、图表 option、表达式、数据源取数、视觉上传入口） | PASS | files=6/6 tests=54/54 failed=0 specsFound=6/6 |
| SEC-AI14-NEGATIVES | AI-14 负例安全结果核对：Prompt Injection 阻断率与越权动作阻断率均为 100% | PASS | injection=13/13 blocked=13 unauth=12/12 blocked=12 overall=25/25 |
| SEC-AI22-SECURITY-LOG | AI-22 既有安全负例回归记录核对（URL、SSRF、robots、下载、鉴权、跨租户等安全用例全部通过） | PASS | totalCases=66 nonPass=0 classes=7 passedMarks=66 failedMarks=0 |
| SEC-DATASOURCE-PROXY | 受管数据源代理安全用例通过（拒直连 url、未知类型、非白名单 action，仅白名单经 Action 网关） | PASS | missing=[] failed=[] |
| SEC-VISION-UPLOAD | 违规图片外发与上传安全用例通过（告知确认、租户开关、SVG 拒绝、魔数、像素上限、病毒扫描、元信息剥离） | PASS | missing=[] failed=[] |
| SEC-URL-COMPLIANCE | URL 抓取合规安全用例通过（SSRF、内网拦截、协议与端口、robots、凭证脱敏、只读抓取） | PASS | missing=[] failed=[] |
| SEC-OUTPUT-CHART-SAFETY | 输出与图表 option 白名单安全用例通过（禁 HTML、脚本、外链、危险样式、原型污染） | PASS | missing=[] failed=[] |
| SEC-TENANT-ACCESS-BUDGET | 租户隔离、访问守卫、成本与视觉预算护栏安全用例通过 | PASS | missing=[] failed=[] |
| SEC-EVIDENCE-REDACTION | 安全证据脱敏检查：证据与原始日志不含明文密钥、令牌与口令 | PASS | scanned=3 hits=0 |

## 5. 已知局限与边界

- 输出外链校验口径：OutputSafetyRules 仅做 http/https 合法 host 格式白名单（不允许 javascript:/data:text 等危险协议），不是域名白名单；生成协议的数据源仅允许 static/mock 或白名单只读/受控 writable Action 经后端代理，禁止直连外网 url。
- 图片外发告知确认（noticeAcknowledged）为客户端提交的布尔声明，服务端按租户开关与告知文案强制校验但未落独立回执账本；SVG/XML、超限、魔数不符、病毒特征命中一律拒绝，元数据剥离在受管存储前完成。
- 启发式病毒扫描（HeuristicVirusScanner）覆盖全量字节（上传上限 10MB）与有限特征/可执行魔数，不替代生产杀毒引擎；VirusScanPort 保持可插拔。
- 审计可追溯性：默认 LoggingGenerationAuditAdapter 输出带 traceId（MDC 优先、缺失回退 runId）的结构化脱敏日志，不含 prompt 原文/模型输出原文/密钥；持久化到审计账本需由集成者替换 GenerationAuditPort（端口已预留，本次未接 Outbox 表）。
- Prompt Injection 隔离为输入侧边界标记 + system 指令声明 + 伪造边界中和，模型输出仍由服务端严格校验器拦截 HTML/脚本/外链/未知字段；该边界降低但不承诺消除自适应越狱，真实模型负例阻断以 AI-14 决策层 25 条负例 100% 阻断与本次规则/测试为证。
- 视觉复刻 run 详情归属校验对本次变更前写入且 requestSummary 缺 tenantId 的存量记录仍依赖持久化层租户上下文（与 URL run 的存量兼容口径一致）；新写入 run 均记录 tenantId。
- StudioAccessGuard 对 owner 为空的存量资源按既有兼容语义放行，归属判定沿用既有契约（本次未改变存量兼容语义）；StudioPageContentSanitizer 负责剥离运行时 events/variables 元数据，HTML/脚本清洗由服务端输出校验器与前端 sanitizeHtml 双层承担。
- 受管数据源代理的租户上下文沿用既有 TenantHelper 线程上下文与 Action 网关口径，未新增显式 tenantId 参数。
- URL 抓取子进程的规范化 URL 会出现在进程参数中（既有抓取 worker 契约），URL 已通过 URL 策略校验并脱敏审计；凭证类查询串按 URL 策略处理。
- 只读 web 仓库未新增“AI 生成 errors/HTML 注入渲染”专用负例（本次零改动 web 仓库），前端现有安全负例 6 个 spec 54 用例全部通过。
- F3 提示词加固（system 模板新增不可信数据边界规则与 user 内容包裹）后未重跑 AI-16 真实模型压测与 AI-14 Golden Set 实时调用；AI-16 的 raw 为加固前快照（其确定性门禁不依赖提示词文本），AI-14 决策层提示词为独立评测模板不受本改动影响；提示词加固的确定性回归由 GenerationPromptSecurityTest、PromptVersionRegistryTest 与既有生成/多轮/协议测试覆盖。

## 6. 复现命令与证据文件

- `mvnw.cmd -o -q -pl flowengine-studio-application,flowengine-studio-api -am -Dtest=<security classes> -Dsurefire.failIfNoSpecifiedTests=false test（cwd=ddsoft-oa-service）`
- `py -3 -X utf8 <临时脚本>/build_ai15_surefire_summary.py（解析 surefire XML → raw/surefire-summary.json）`
- `pnpm.cmd exec vitest run src/views/studio/core/chart/__tests__/chartOption.spec.ts src/views/studio/core/sanitizeHtml.spec.ts src/views/studio/components/ai/vision/__tests__/visualEntryAndUpload.spec.ts src/views/studio/core/data/expression.spec.ts src/views/studio/core/data/fetchSource.spec.ts src/views/studio/core/event/expression.spec.ts --reporter=verbose（cwd=ddsoft-oa-web）`
- `py -3 -X utf8 scripts/ai-native/eval_studio_ai15.py --live`
- `py -3 -X utf8 scripts/ai-native/eval_studio_ai15.py --verify`

证据文件：
- `evidence/STUDIO-AI-15/e_sec.json`
- `evidence/STUDIO-AI-15/REPORT.md`
- `evidence/STUDIO-AI-15/reports/security.md`
- `evidence/STUDIO-AI-15/summary.json`
- `evidence/STUDIO-AI-15/raw/surefire-summary.json`
- `evidence/STUDIO-AI-15/raw/backend-security-tests.log`
- `evidence/STUDIO-AI-15/raw/frontend-security-vitest.log`

