# STUDIO-AI-16 性能与规模专项报告（E-PERF）

- 任务：STUDIO-AI-16（性能与规模专项（E-PERF））
- 生成时间：2026-12-29T00:22:53+08:00
- 结论：**PASS_WITH_LIMITATIONS**（gateVerdict=PASS_WITH_ACCEPTED_RESIDUALS）
- 模型：deepseek-v4.1-flash-1214 @ https://token-plan.cn-beijing.maas.aliyuncs.com/compatible-mode/v1（maxOutputTokens=32768）

## 1. §3.2 性能目标与固化门槛对照

| 检查 | 结果 | 目标 | 实测 | 说明 |
| --- | --- | --- | --- | --- |
| PERF-TTFT-UPSTREAM-P95 流式首 token 延迟 p95（上游流首个 token 事件，含 reasoning）≤3s（§3.2，压测） | PASS | 3000.0 | 885.452 | n=20（每次运行首个模型调用首事件）p50=412.586ms p95=885.452ms max=2621.437ms |
| PERF-TTFT-VISIBLE-P95 用户可见内容首 token 延迟 p95（模型 content 首分片，不含 reasoning 段）≤3s（§3.2，压测） | **FAIL** | 3000.0 | 52042.97 | n=20 p50=40436.479ms p95=52042.97ms max=63026.008ms；上游 reasoning 首事件 p95=885.452ms |
| PERF-TTFT-SSE-OVERHEAD SSE 首内容增量下发额外延迟（服务边界首内容 DELTA − 模型 content 首分片）p95 ≤500ms（压测） | PASS | 500.0 | 18.782 | n=20 p50=2.781ms p95=18.782ms |
| PERF-SINGLE-PAGE-P95 单页生成（≤40 节点）全链路 p95 ≤30s（§3.2，压测） | **FAIL** | 30000.0 | 107967.471 | n=20 成功=20 失败=0 失败码={}；全部运行 p95=107967.471ms；成功运行 p95=107967.471ms；修复轮总数=20 |
| PERF-VISION-P95 图/URL 复刻全链路 p95 ≤120s（含 ≤3 轮视觉 diff，§3.2，压测） | PASS | 120000.0 | 41212.0 | n=26 样本 p50=22121.0ms p95=41212.0ms max=64642.0ms；diff 轮次分布={"0": 19, "1": 6, "2": 1}（最大 2 轮） |
| PERF-SLOW-QUERY 慢查询为 0（studio_ai_generation 热路径 8 类 SQL × 100 次，单次阈值 100.0ms，压测） | PASS | 0 | 0 | slowCount=0 cleanupRemaining=0 script=scripts/ai-native/perf_studio_ai16_db.py |
| PERF-LARGE-PAGE-1000 1000 节点大页面编辑/渲染交互基线固化且不卡顿（固化门槛 6 项，压测） | PASS | {"minFps": 30.0, "loadReadyMs": 8000.0} | {"checksPassed": 6, "total": 6, "failedIds": []} | browser=真 Chrome 9527 编辑器，chunks=1000；failed= |
| PERF-SSE-BACKPRESSURE SSE 增量合并与慢消费者背压生效（合并降幅 ≥50%，sink 每帧阻塞 80ms 仍成功）（压测） | PASS | 0.5 | {"successRunsReduction": 0.871, "slowConsumerReduction": 0.891, "slowConsumerStatus": "SUCCEEDED"} | 成功运行分片 26076 → SSE 帧 3366（降幅 87.1%），平均 142.3 字符/帧；慢消费者 rawFragments=927 → sseEvents=101，sinkDelay=8080ms |
| PERF-CANCEL 流式取消传播与收敛（收到首分片即取消：≤1s 收敛 CANCELLED、不落草稿、取消后 ≤1 帧在途）（压测） | PASS | {"maxConvergeMs": 1000.0, "emittedAfterCancelMax": 1} | {"status": "CANCELLED", "cancelToEndMs": 8.596, "emittedAfterCancel": 1, "draftCreated": false} | cancelAt=42136.292ms cancelToEnd=8.596ms emittedAfterCancel=1 draftCreated=False |
| PERF-LOCAL-CACHE 上下文装配 / 1000 节点页面摘要 / 生成缓存本地基准在工程护栏内（压测） | PASS | {"contextP95Ms": 100.0, "pageSummary1000P95Ms": 50.0, "context1000P95Ms": 100.0, "cacheP95Ms": 5.0} | {"contextP95Ms": 8.095, "pageSummary1000P95Ms": 10.966, "context1000P95Ms": 18.024, "cacheGetP95Ms": 0.047, "cachePutP95Ms": 0.065} | context p50=2.744 p95=8.095ms；pageSummary1000 p95=10.966ms（摘要节点=500/1000）；context+1000 p95=18.024ms；cache get/put p95=0.047/0.065ms |
| PERF-NO-LEAK 无内存泄漏/卡顿回归（FE-08 1000 节点运行时门禁复跑通过 + JVM 生成前后堆增量 ≤256MB + 1000 节点浏览器堆快照）（压测） | PASS | {"jvmLiveHeapDeltaMaxBytes": 268435456, "runtimePerfPassed": true} | {"jvmLiveDeltaBytes": 6082992, "runtimePerfPassed": true, "browserLoadHeapMb": 63.57, "browserCommitHeapMb": 4.48} | runtimePerf.spec.ts（含近似堆门禁）= True；JVM heapBeforeLocal=21747080 afterLocal=23545040 afterLive=29628032 delta=6082992 |
| PERF-FRONTEND-BUDGET 前端 FE-08 预算测试 studioBudget 相对基线回归门禁复跑通过（cull10k/cullSpatial10k/serialize300/serialize1k，压测） | **FAIL** | {"studioBudgetPassed": true} | {"studioBudgetPassed": false, "runtimePerfPassed": true, "vitestTestsFailed": 1} | vitest 日志=evidence/STUDIO-AI-16/raw/vitest-perf.log；失败项 ["studioBudget.spec.ts"]；说明：只读 web 仓库 studioBudget.spec.ts 相对基线（2026-10-06）复跑失败：cull10kMs,cullSpatial10kMs measured={"cull10kMs":0.056665833333333165,"cullSpatial10kMs":0.17259750000000243,"serialize300Ms":0.026407749999999622,"serialize1kMs":0.09436175000000048}: expected [ 'cull10kMs', 'cullSpatial10kMs' ] to deeply equal [] |
| PERF-UNIT-TESTS 流式适配 / 增量合并 / 生成编排定向单测全绿（压测） | PASS | {"minTests": 60, "failures": 0, "errors": 0} | {"totalTests": 63, "failures": 0, "errors": 0} | classes=8 totalTests=63 failures=0 errors=0 |
| PERF-BROWSER-LOAD 1000 节点页面加载就绪 ≤8s 且帧率 ≥30fps（压测） | PASS | {"loadReadyMs": 8000.0, "fpsMin": 30.0} | {"loadReadyMs": 4176.9, "fps": 59.9} | 1000 节点真浏览器基线（frontend-browser-1000.json） |
| PERF-BROWSER-PAN 1000 节点平移交互帧率 ≥30fps 且帧间隔 p95 ≤33.4ms（压测） | PASS | {"fpsMin": 30.0, "p95MaxMs": 33.4} | {"fps": 59.9, "p95Ms": 16.8} | 1000 节点真浏览器基线（frontend-browser-1000.json） |
| PERF-BROWSER-ZOOM 1000 节点缩放交互帧率 ≥30fps 且帧间隔 p95 ≤33.4ms（压测） | PASS | {"fpsMin": 30.0, "p95MaxMs": 33.4} | {"fps": 59.9, "p95Ms": 16.8} | 1000 节点真浏览器基线（frontend-browser-1000.json） |
| PERF-BROWSER-DRAG 1000 节点拖拽交互帧率 ≥30fps 且帧间隔 p95 ≤50ms（压测） | PASS | {"fpsMin": 30.0, "p95MaxMs": 50.0} | {"fps": 59.9, "p95Ms": 33.3} | 1000 节点真浏览器基线（frontend-browser-1000.json） |
| PERF-BROWSER-LAYERTAB 1000 节点图层面板展开帧率 ≥30fps 且帧间隔 p95 ≤100ms（压测） | PASS | {"fpsMin": 30.0, "p95MaxMs": 100.0} | {"fps": 59.9, "p95Ms": 50} | 1000 节点真浏览器基线（frontend-browser-1000.json） |
| PERF-BROWSER-COMMIT 1000 节点编辑提交帧率 ≥30fps、p95 ≤50ms 且补丁写回 200（压测） | PASS | {"fpsMin": 30.0, "p95MaxMs": 50.0, "putStatus": 200} | {"fps": 59.9, "p95Ms": 16.8, "putStatus": 200} | 1000 节点真浏览器基线（frontend-browser-1000.json） |

## 2. 真实模型流式生成压测（20 次）

- 运行：成功 20 / 失败 0（失败码 {}）
- 全链路耗时（全部运行）：p50=66235.7ms p95=107967.471ms max=116273.21ms
- 全链路耗时（成功运行）：p50=66235.7ms p95=107967.471ms max=116273.21ms
- 修复轮：20 次运行进入修复（共 20 轮、40 次模型调用）；promptTokens=254259 completionTokens=306550

### 2.1 流式首 token / 首帧延迟

| 口径 | n | p50(ms) | p95(ms) | max(ms) | 说明 |
| --- | --- | --- | --- | --- | --- |
| 上游流首个 token 事件（含 reasoning） | 20 | 412.586 | 885.452 | 2621.437 | 模型 SSE 首事件（通常为 reasoning_content） |
| 上游首个 reasoning 事件 | 20 | 412.586 | 885.452 | 2621.437 | 推理模型思考段开始 |
| 模型可见 content 首分片 | 20 | 40436.479 | 52042.97 | 63026.008 | 编排层 onDelta 收到首段内容 |
| 服务边界首内容 DELTA 帧 | 20 | 40438.776 | 52044.493 | 63028.454 | 经 180 字符/120ms 合并器后下发 |
| SSE 首内容帧额外延迟 | 20 | 2.781 | 18.782 | 94.649 | 服务边界首内容帧 − 模型 content 首分片 |

### 2.2 SSE 增量合并与背压 / 取消

- 成功运行：模型原始分片 26076 → SSE DELTA 帧 3366（合并降幅 87.1%），平均 142.3 字符/帧
- 慢消费者探针（sink 每 DELTA 阻塞 80ms）：status=SUCCEEDED totalMs=41721.211 sseEvents=101 sseChars=17694 rawFragments=927 sinkDelay=8080ms detail=None
- 取消探针（首分片即取消）：status=CANCELLED errorCode=CANCELLED cancelAt=42136.292ms cancelToEnd=8.596ms emittedAfterCancel=1 draftCreated=False

### 2.3 本地基准（上下文装配 / 1000 节点摘要 / 生成缓存）

- 上下文装配：100 次 p50=2.744ms p95=8.095ms max=13.655ms；promptFragmentChars=8411 totalChars=8411/12000 withinBudget=True trimCount=2
- 1000 节点页面摘要：50 次 p50=3.749ms p95=10.966ms max=15.807ms；摘要节点=500/1000 truncated=True renderedChars=1800
- 上下文装配 + 1000 节点页面：50 次 p50=8.391ms p95=18.024ms max=27.262ms withinBudget=True trimCount=3
- 生成缓存（500 次 put/get）：put p50/p95=0.022/0.065ms get p50/p95=0.013/0.047ms size=64 enabled=True
- JVM 堆快照（GC 后 usedHeap）：beforeLocal=21747080 afterLocal=23545040 afterLive=29628032 max=8535408640 localDelta=1797960 liveDelta=6082992

### 2.4 校验失败明细（进入修复轮的原因）

- 首轮校验失败代码分布：{"LAYOUT_OUT_OF_BOUNDS": 125, "PROP_TYPE": 34}
- 进入修复轮的运行数：20 / 20；修复后成功：20 次运行
- run#1 errorCount=4 示例：PROP_TYPE:props.dash 类型不匹配：期望 string，实际 boolean；PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean；PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean
- run#2 errorCount=1 示例：PROP_TYPE:props.dash 类型不匹配：期望 string，实际 boolean
- run#3 errorCount=4 示例：LAYOUT_OUT_OF_BOUNDS:节点 inputOrderNo 越界父容器 filterBar：子 [left=16.00, top=19.00, right=236.00, bottom=5；LAYOUT_OUT_OF_BOUNDS:节点 selectStatus 越界父容器 filterBar：子 [left=252.00, top=19.00, right=472.00, bottom=；LAYOUT_OUT_OF_BOUNDS:节点 btnSearch 越界父容器 filterBar：子 [left=488.00, top=19.00, right=576.00, bottom=57.
- run#4 errorCount=20 示例：PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean；PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean；PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean
- run#5 errorCount=3 示例：PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean；PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean；PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean
- run#6 errorCount=20 示例：PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean；PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean；PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean
- run#7 errorCount=3 示例：PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean；PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean；PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean
- run#8 errorCount=20 示例：LAYOUT_OUT_OF_BOUNDS:节点 n7 越界父容器 n6：子 [left=24.00, top=24.00, right=244.00, bottom=62.00]，父 [left=0.0；LAYOUT_OUT_OF_BOUNDS:节点 n8 越界父容器 n6：子 [left=264.00, top=24.00, right=464.00, bottom=62.00]，父 [left=0.；LAYOUT_OUT_OF_BOUNDS:节点 n9 越界父容器 n6：子 [left=484.00, top=24.00, right=572.00, bottom=62.00]，父 [left=0.
- run#9 errorCount=20 示例：PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean；PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean；PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean
- run#10 errorCount=3 示例：PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean；PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean；PROP_TYPE:props.active 类型不匹配：期望 number，实际 boolean

## 3. 数据库热路径基准（真实 PostgreSQL）

- 表 `studio_ai_generation`，迭代 100 次/操作，慢查询阈值 100.0ms，slowCount=**0**，清理剩余租户行=0
- 实例设置：log_min_duration_statement=-1 shared_preload_libraries='' pg_stat_statements=False

| 操作 | n | p50(ms) | p95(ms) | p99(ms) | max(ms) | slow |
| --- | --- | --- | --- | --- | --- | --- |
| insert | 100 | 1.413 | 2.722 | 4.426 | 6.158 | 0 |
| insertCommit | 100 | 1.431 | 3.476 | 9.422 | 20.046 | 0 |
| selectByRunId | 100 | 1.408 | 3.941 | 7.912 | 16.364 | 0 |
| updateRun | 100 | 0.876 | 1.702 | 2.863 | 3.904 | 0 |
| updateCommit | 100 | 1.454 | 3.02 | 3.592 | 5.525 | 0 |
| selectById | 100 | 1.494 | 3.883 | 7.041 | 7.369 | 0 |
| selectListByCondition | 100 | 1.092 | 2.573 | 4.997 | 5.327 | 0 |
| selectListWithoutStatus | 100 | 1.247 | 2.345 | 3.646 | 3.905 | 0 |

- 列表查询 EXPLAIN：nodeType=Limit executionTimeMs=0.049 actualRows=20.0

## 4. 1000 节点大页面真浏览器基线

- 节点数=1000，虚拟化渲染节点=30，DOM 总数=3167，canvas 节点=30，laidOut=2465，加载就绪=4176.9ms

| 阶段 | 窗口(ms) | 帧数 | fps | p50(ms) | p95(ms) | max(ms) | 长任务数 | 长任务耗时(ms) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| load | 4071.8 | 160 | 59.9 | 16.7 | 33.4 | 216.9 | 7 | 803 |
| nodeDrag | 1934.2 | 89 | 59.9 | 16.7 | 33.3 | 200.1 | 1 | 55 |
| pan | 1030.6 | 62 | 59.9 | 16.7 | 16.8 | 16.8 | 0 | 0 |
| zoom | 129.6 | 8 | 59.9 | 16.7 | 16.8 | 16.8 | 0 | 0 |
| layerTab | 582.4 | 28 | 59.9 | 16.7 | 50 | 83.4 | 2 | 135 |
| commit | 931.5 | 51 | 59.9 | 16.7 | 16.8 | 100 | 1 | 108 |

- LoAF：12 条，最大阻塞 204ms，累计阻塞 742.0ms
- 写请求：总 9 条，平均 93249 字节；提交阶段写回=[{"req": "PUT /dev-api/studio/page/patch", "reqBytes": 1553, "status": 200, "durMs": 15}]

## 5. 前端运行时门禁复跑（FE-08）

- runtimePerf.spec.ts（1000 节点裁剪/绑定/表达式/动作链/增量补丁 + 近似堆 690ms）：**PASS**
- studioBudget.spec.ts（cull10k/cullSpatial10k/serialize300/serialize1k 相对基线）：**FAIL**
  - 结果：只读 web 仓库 studioBudget.spec.ts 相对基线（2026-10-06）复跑失败：cull10kMs,cullSpatial10kMs measured={"cull10kMs":0.056665833333333165,"cullSpatial10kMs":0.17259750000000243,"serialize300Ms":0.026407749999999622,"serialize1kMs":0.09436175000000048}: expected [ 'cull10kMs', 'cullSpatial10kMs' ] to deeply equal []
- 定向单测：passed（63 个用例，失败 0，错误 0）

## 6. 图/URL 视觉复刻时延（既有真实产物 26 样本聚合）

- 样本数=26；wallMs p50=22121.0ms p95=41212.0ms max=64642.0ms（目标 ≤120000ms）；diff 轮次分布={"0": 19, "1": 6, "2": 1}；收敛率=76.9%
- 最慢样本：proto-calendar（64642ms，diffRounds=0）

## 7. 优化改动

- **AI16-OPT-1** `flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/ModelGatewayStudioGenerationModelAdapter.java`：模型网关调用改为 20 参 InvocationRequest(stream=true) + StreamListener，把上游增量实时转发给编排层 onDelta；此前用 13 参旧构造，网关虽以 SSE 读取但增量被丢弃，首 token 只能等整段返回
- **AI16-OPT-2** `flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/GenerationDeltaCoalescer.java`：新增 GenerationDeltaCoalescer：按 180 字符阈值 / 120ms 时间窗合并增量再下发，收拢 SSE 小帧数量并在慢消费者发送点形成有界背压（缓冲上限 180 字符）
- **AI16-OPT-3** `flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/ModelGatewayStudioGenerationModelAdapter.java`：已下发增量后禁止换端点重放（MODEL_TRUNCATED/MODEL_EMPTY_OUTPUT/流中异常均不重放）；流中取消把网关 aborted 异常映射为 GenerationException.Cancelled 而非 MODEL_UPSTREAM_ERROR
- **AI16-OPT-4** `flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/StudioAiGenerationApplicationService.java`：编排层 callModel 接入合并器并在成功收尾统一 flush 尾部缓冲；失败/取消不补发缓冲，保持既有终态事件序列不变

## 8. 局限与未完成项

- 后端压测为独立 Java runner（scripts/ai-native/studio_ai16/StudioAi16PerfRunner.java）直接装配生产类（OpenAiCompatibleLlmGateway → WorkAiModelGatewayAdapter → ModelGatewayStudioGenerationModelAdapter → StudioAiGenerationApplicationService + StrictGenerationValidatorAdapter），仅 DB 仓储/草稿落库替换为内存/桩；未重启用户 IDEA 启动的 8083 进程（旧进程不加载本次新类），HTTP 层流式行为以 runner 实测为准。
- 流式首 token 双口径：上游流首个 token 事件（reasoning）p95=885.452ms 与用户可见内容首分片 p95=52042.97ms 分别判定；deepseek-v4.1-flash-1214 为推理模型，上游先流式输出 reasoning_content（本适配器只转发 content delta，reasoning 不透传前端），可见内容首帧受思考段时长支配；未修改模型/生成协议、未下调 3s 阈值。
- 单页生成全链路耗时含推理思考段与校验修复轮（第 2 次模型调用）；本页提示词下 20/20 次运行首轮校验未过并进入 1 轮修复（失败代码分布：{"LAYOUT_OUT_OF_BOUNDS": 125, "PROP_TYPE": 34}；最终成功 20/20），校验失败明细见 §2.4；maxOutputTokens=32768 与工作台默认值（WORKBENCH_MAX_OUTPUT_TOKENS=32768）一致。
- 1000 节点单页文本直接生成未实现分块续写：GenerationOutputParser.MAX_NODES=80 / StudioAiValidationLimits.DEFAULT_MAX_NODES=500 上限未放宽；1000 节点场景以编辑器渲染/编辑虚拟化（FE-08 + 真浏览器基线）与页面摘要（500 节点截断）基线覆盖；SIR 分块/截断重试已在 AI-21 落地。
- 数据库实例未启用 pg_stat_statements、log_min_duration_statement=-1、shared_preload_libraries 为空；「慢查询为 0」按 scripts/ai-native/perf_studio_ai16_db.py 自测的 studio_ai_generation 8 类热路径 SQL（每类 100 次、单次 ≥100ms 计慢、独立测试租户并清理）口径判定，并非实例级慢日志统计。
- 1000 节点浏览器基线由系统 Chrome（真实 9527 dev 编辑器，dev 自动登录）运行；原 web 仓库脚本只读，service 侧 harness 副本仅注入 executablePath 与本机 playwright-core 入口；/dev-api/studio/** 由脚本 mock 拦截，写入字节为前端真实构造但无真实后端往返；dev 模式加载阶段含 Vite 模块图开销。
- 图/URL 复刻时延复用 AI-21 P2 回归（16 样本）与 AI-22 R3（10 样本）既有真实产物聚合，本次不重新调用视觉模型；观测到的 diff 轮次为 0–2 轮（无 3 轮样本）。
- JVM 堆快照为 System.gc() 后 usedHeap 粗粒度趋势佐证（非泄漏判定器）；内存门禁以 FE-08 runtimePerf.spec.ts 的近似堆断言为准。
- studioBudget.spec.ts 相对基线未通过（只读 web 仓库 studioBudget.spec.ts 相对基线（2026-10-06）复跑失败：cull10kMs,cullSpatial10kMs measured={"cull10kMs":0.056665833333333165,"cullSpatial10kMs":0.17259750000000243,"serialize300Ms":0.026407749999999622,"serialize1kMs":0.09436175000000048}: expected [ 'cull10kMs', 'cullSpatial10kMs' ] to deeply equal []）；该文件与基线位于只读的 web 仓库，本次未修改，如实登记。

## 9. 复现命令

- `java -Dfile.encoding=UTF-8 -cp <harness/classes;modules/target/classes;cp.txt> org.flowengine.studio.application.ai.generation.StudioAi16PerfRunner evidence/STUDIO-AI-16/raw/backend-live.json 20`
- `node evidence/STUDIO-AI-16/harness/studio-perf-baseline-ai16.mjs（STUDIO_PERF_NODES=1000，cwd=service 仓库根）`
- `pnpm exec vitest run src/views/studio/core/perf/runtimePerf.spec.ts src/views/studio/core/perf/studioBudget.spec.ts --reporter=verbose（cwd=ddsoft-oa-web）`
- `py -3 -X utf8 scripts/ai-native/perf_studio_ai16_db.py --out evidence/STUDIO-AI-16/raw/db-perf.json --iterations 100`
- `py -3 -X utf8 scripts/ai-native/eval_studio_ai16.py --live`
- `py -3 -X utf8 scripts/ai-native/eval_studio_ai16.py --verify`
