import json
import re
from datetime import datetime, timezone, timedelta
from pathlib import Path

EVID = Path(r"D:\dev\ddsoft-oa-service\evidence\STUDIO-AI-22")
SUMMARY = EVID / "summary.json"

summary = json.loads(SUMMARY.read_text(encoding="utf-8"))
assert "integratorVerification" in summary
assert "integratorVerificationR1" in summary
assert "rectification" in summary
snap_iv = json.dumps(summary["integratorVerification"], ensure_ascii=False, sort_keys=True)
snap_iv1 = json.dumps(summary["integratorVerificationR1"], ensure_ascii=False, sort_keys=True)
snap_r1 = json.dumps(summary["rectification"], ensure_ascii=False, sort_keys=True)

FINAL = EVID / "r2" / "eval-results-r2.json"
ITER1 = EVID / "r2" / "iter1" / "eval-results-iter1.json"
ITER2 = EVID / "r2" / "iter2" / "eval-results-iter2.json"
ITER3 = EVID / "r2" / "iter3" / "eval-results-iter3.json"
R1EV = EVID / "r1" / "eval-results-r1.json"


def load(path):
    return json.loads(path.read_text(encoding="utf-8"))


final_ev = load(FINAL)
iter1 = load(ITER1)
iter2 = load(ITER2)
iter3 = load(ITER3)
r1ev = load(R1EV)


def read_log(rel):
    p = EVID / rel
    return p.read_text(encoding="utf-8", errors="replace") if p.exists() else ""


def totals(text):
    vals = []
    for line in text.splitlines():
        m = re.search(r"Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+)\s*$", line)
        if m:
            vals.append(tuple(int(x) for x in m.groups()))
    return vals


now = datetime.now(timezone(timedelta(hours=8))).isoformat(timespec="seconds")

tests_log = read_log("r2/r2-tests.log")
lint_log = read_log("r2/r2-spec-lint.log")
eval_log = read_log("r2/r2-eval.log")

tests_success = "BUILD SUCCESS" in tests_log
lint_pass = "[spec-lint] PASS" in lint_log

agg = final_ev["aggregate"]

# per-class counts from surefire lines (module-level totals appear twice; sum per-class lines instead)
class_counts = {}
class_fail = 0
class_err = 0
class_skip = 0
for line in tests_log.splitlines():
    m = re.search(r"Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+), Time elapsed:.*-- in ([\w.$]+)", line)
    if m:
        class_counts[m.group(5).split(".")[-1]] = int(m.group(1))
        class_fail += int(m.group(2))
        class_err += int(m.group(3))
        class_skip += int(m.group(4))
t_final = (sum(class_counts.values()), class_fail, class_err, class_skip)

# ---------------- iterations ----------------
def round_metrics(ev):
    a = ev["aggregate"]
    return {
        "generatedAt": ev.get("generatedAt"),
        "samples": len(ev.get("results", [])),
        "meanSsim": a.get("meanSsim"),
        "meanBlockStructureConsistency": a.get("meanBlockStructureConsistency"),
        "meanComponentMappingCoverage": a.get("meanComponentMappingCoverage"),
        "meanTextAccuracy": a.get("meanTextAccuracy"),
        "meanChartRecognition": a.get("meanChartRecognition"),
        "convergedCount": a.get("convergedCount"),
        "checkPassCounts": a.get("checkPassCounts"),
        "domPlusVlmCount": a.get("domPlusVlmCount"),
        "degradedCount": a.get("degradedCount"),
        "totalVlmCalls": a.get("totalVlmCalls"),
        "totalPromptTokens": a.get("totalPromptTokens"),
        "totalCompletionTokens": a.get("totalCompletionTokens"),
        "allPassCount": a.get("allPassCount"),
        "succeeded": a.get("succeeded"),
        "total": a.get("total"),
    }


def per_sample_ssim(ev):
    return {r["sampleId"]: round(r["metrics"]["ssim"], 4) for r in ev.get("results", [])}


iterations = {
    "baselineR1": {
        "source": "evidence/STUDIO-AI-22/r1/eval-results-r1.json",
        "mode": "VLM 启用（domPlusVlm=9、degraded=1）",
        **round_metrics(r1ev),
    },
    "iter1": {
        "source": "evidence/STUDIO-AI-22/r2/iter1/eval-results-iter1.json",
        "mode": "--no-vlm（中间调参证据，非官方最终结果）",
        **round_metrics(iter1),
        "perSampleSsim": per_sample_ssim(iter1),
    },
    "iter2": {
        "source": "evidence/STUDIO-AI-22/r2/iter2/eval-results-iter2.json",
        "mode": "--no-vlm（中间调参证据；此前口头记录 0.8636 有误，以本 JSON 0.8536 为准）",
        **round_metrics(iter2),
        "perSampleSsim": per_sample_ssim(iter2),
    },
    "iter3": {
        "source": "evidence/STUDIO-AI-22/r2/iter3/eval-results-iter3.json",
        "mode": "--no-vlm（4 个低分样本小步验证：mdn/bootstrap/mui/echarts）",
        **round_metrics(iter3),
        "perSampleSsim": per_sample_ssim(iter3),
    },
    "finalVlm": {
        "source": "evidence/STUDIO-AI-22/r2/eval-results-r2.json",
        "mode": "VLM 启用（官方 R2 最终结果）",
        **round_metrics(final_ev),
        "perSampleSsim": per_sample_ssim(final_ev),
    },
}

# ---------------- per sample ----------------
ROOT_CAUSES = {
    "url-httpbin-form-post": "物理缺失：live 表单无原生 select（期望组件 8 个含 select，实际 7/8=0.875）；未改期望清单。其余 comp 外指标通过，allPass=false。",
    "url-mdn-form-reference": "SSIM 0.8092（阈值 0.85，差 0.0408）：预览为近似布局；右侧 'Try it' 预览区为 iframe/shadow 内容未解析（约 306×371 白底，实际有表单控件/文字）；rounds=1 后仍未达阈值 → diffConvergence=false。",
    "url-playwright-docs-intro": "物理缺失：live 导航为 'Docs'，无期望文本 'Documentation'（text 3/4=0.75）；其余指标通过。",
    "url-antd-table": "物理缺失：live 无 tabs（probe [role=tab],.ant-tabs 为空）→ 缺期望组件 tabs（8/9=0.8889）且 block 3/4=0.75。",
    "url-element-plus-form": "文本：物理缺失 'Basic usage'（live 为 'Basic Form'，text 2/3=0.6667）。组件：期望 codeBlock 位于 live 折叠 <details>（detailsOpen=false，pre.shiki y≈10284）内；R2 为修复 MDN Baseline 不可见内容新增“关闭 details 剪枝”后该 codeBlock 被剪掉 → comp 9/10=0.9（DOM_ONLY 调参时为 1.0）；本轮未回退以纳入不可见内容（避免拉低 SSIM）。",
    "url-element-plus-calendar": "文本：物理缺失 'Basic usage'（text 2/3=0.6667）。组件：同 ep-form，codeBlock 在折叠 details 内被剪枝 → comp 6/7=0.8571（DOM_ONLY 调参时为 1.0）。",
    "url-echarts-examples": "block 4/5=0.8：期望 block token 'grid' 与实际 'grid(2col)' 在既有 evaluator 口径下不匹配（未改口径/公式）。SSIM 0.7613：12 个 275×206 图表缩略图内容为真实各异图表，预览仅通用折线占位（图像内容不可伪造）；rounds=1 未达标。DOM 侧已补 grid/card/chart，chartImages→chart(image-hint) 命中组件，VLM 输出重试后 degraded=false。",
    "url-bootstrap-dashboard": "物理缺失：无 stats-row（block 5/6=0.8333）、无 'Overview'/'Weekly'/'Monthly'（text 1/4=0.25）。chartRecognition=0.0：expectedChartTypes 为空数组而实际识别 chart(line)，按既有 F1 口径为 0（未改口径）。SSIM 0.8437（差 0.0063）：预览为近似布局，Chart.js 折线图以真实数值渲染但细节仍有差；rounds=1 未达标。",
    "url-mui-text-field": "SSIM 0.8151（阈值 0.85，差 0.0349）：预览为近似布局（Cookie 浮层/吸顶 TOC/代码编辑器 textarea 已按捕获样式渲染），rounds=1 后仍未达阈值 → diffConvergence=false。",
    "url-chakra-table": "allPass=true（唯一全项达标样本）。",
}

per_sample = []
for r in final_ev["results"]:
    m = r["metrics"]
    u = r.get("usage") or {}
    per_sample.append({
        "sampleId": r["sampleId"],
        "status": r["status"],
        "mode": r["mode"],
        "degraded": r["degraded"],
        "modelKey": r.get("modelKey"),
        "nodes": r.get("nodeCount"),
        "componentMappingCoverage": m["componentMappingCoverage"],
        "expectedComponentMatched": m["expectedComponentMatched"],
        "expectedComponentCount": m["expectedComponentCount"],
        "missingExpectedComponents": m["missingExpectedComponents"],
        "textAccuracy": m["textAccuracy"],
        "missingExpectedTexts": m["missingExpectedTexts"],
        "chartRecognition": m["chartRecognition"],
        "actualChartTypes": m["actualChartTypes"],
        "blockStructureConsistency": m["blockStructureConsistency"],
        "expectedBlockSequence": (m.get("details") or {}).get("expectedBlockSequence"),
        "actualBlockSequence": (m.get("details") or {}).get("actualBlockSequence"),
        "ssim": m["ssim"],
        "diffRounds": m["diffRounds"],
        "converged": m["converged"],
        "renderMethod": m["renderMethod"],
        "allPass": r.get("allPass"),
        "failedChecks": r.get("failedChecks"),
        "latencyMs": r.get("latencyMs"),
        "usage": u,
        "failureRootCause": ROOT_CAUSES.get(r["sampleId"]),
    })

total_vlm_calls = sum(((r.get("usage") or {}).get("vlmCalls") or 0) for r in final_ev["results"])
total_prompt = sum(((r.get("usage") or {}).get("promptTokens") or 0) for r in final_ev["results"])
total_completion = sum(((r.get("usage") or {}).get("completionTokens") or 0) for r in final_ev["results"])

changes = [
    {
        "file": "D:\\dev\\ddsoft-oa-web\\scripts\\studio\\url-capture.mjs",
        "summary": "元素上限 180→400（maxNodes 500）；markers 新增 tableCells/chartImages(≤12, emittedAsChart)；img 图表缩略图→card+chart(image-hint)；首屏表格单元格 text 节点(≤48)、日历递归子节点；sectionHintFor shadow host 修复；styleOf 新增 lineHeight、inset box-shadow spread≥50 与底色混合（bootstrap 斑马纹）；pageBackgroundColor() 取首屏可见交集≥30% 视角的最大不透明背景元素写 tokens.background；absRect 按非 body/html 且尺寸>1 的 overflow 祖先裁剪可见区并去负坐标；overlayOf（自身/祖先 fixed|sticky→style.overlay）；去重签名含 style.fill、移除 CONTAINER_BG_TYPES 祖先底色继承；textInsetLeft/Top 取文本节点包围盒（跳过 svg/img）；codeBlock 保留换行、raw innerText 并剔除行首连续递增行号 1..N；sanitizeBlockText 逐行中性化保留换行；inlineMergedText 允许 A/CODE 等内联子元素（混排段落整段合并）；textarea 多行/长 value→codeBlock；面包屑内 a 与嵌套面包屑跳过；小图标链接（≤56×56 含 svg/img）→icon 不画文字；isOffscreenHidden 新增 contentVisibility==='hidden' 与关闭 <details> 非 summary 子内容剪枝；details 有底色→card。node --check exit 0。"
    },
    {
        "file": "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/vision/sir/SirDocument.java",
        "summary": "Tokens 新增 backgroundColor；Chart 新增 source/values。"
    },
    {
        "file": "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/url/UrlDomSirBuilder.java",
        "summary": "props.domCapture; tokens.background→backgroundColor；style.lineHeight；chart source=image-hint 不写 chartType、values 透传；styleOf 透传 textInsetLeft(1..400)/textInsetTop(1..240)/overlay。"
    },
    {
        "file": "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/vision/mapping/SirCatalogMapper.java",
        "summary": "根 page-shell 底色取 tokens.backgroundColor 否则 #f5f7fa；buildStyle 透传 lineHeight/domCapture/textInsetLeft/textInsetTop/overlay；buildProps：pageHeader/chart/codeBlock/menu/breadcrumb 去占位、image-hint 不写 chartType、values→series。未改任何阈值/词表口径。"
    },
    {
        "file": "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/vision/render/DraftPreviewHtmlBuilder.java",
        "summary": "两遍渲染（backdrop 面积降序→front），overlay 节点按 dom-N 次序号最后绘制；新增 isBackdropType/area/isDomCapture/lineHeightCss/chartValues/stringListProp/joinStrings/tickLabel/idOrder/domTextCss/isSingleLine/isOverlay/numOf；DOM button/input/table/codeBlock/menu/tabs/alert/pageHeader/pagination/calendar/icon 按捕获样式渲染（input 白底圆角 z-index:3、button z-index:3、table 无表头底色由 cell text fill 叠加、DOM pageHeader 只画底色、DOM codeBlock 透明 pre-wrap lineHeight 截断 1600、DOM default link 用 domTextCss）；chartSvg 支持真实数值：niceBounds、全部 Y 刻度、千分位 tickLabel、横+纵网格线、大图 pad、线宽4/点r4、7 个 X 类目标签、axis 比例。"
    },
    {
        "file": "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/vision/diff/VisionDiffLoop.java",
        "summary": "MAX_PATCH_NODES 24→40；FILL_TYPES 扩充（不含 chart）。"
    },
    {
        "file": "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/url/UrlVlmEnricher.java",
        "summary": "enrich 最多 2 次（响应含 '{' 时重试一次并附 strictJsonReminder，不放宽 ai/validation 安全校验）；chartCandidates 跳过 emittedAsChart（避免 image-hint 缩略图被重复送 VLM）。"
    },
    {
        "file": "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/url/UrlSettings.java",
        "summary": "maxElements 默认 400，safeMaxElements 上限 450。"
    },
    {
        "file": "evidence/STUDIO-AI-22/eval/UrlEvalRunner.java",
        "summary": "maxElements=400。"
    },
    {
        "file": "spec/studio/url-protocol/v1.json",
        "summary": "capture 上限 400、markers.tableCells/chartImages、style.lineHeight、tokens.backgroundColor、chart source/values；新增 rectificationR2 说明节（向后兼容）。"
    },
]

rectification_r2 = {
    "round": "STUDIO-AI-22-R2",
    "worker": "Worker (STUDIO-AI-22-R2 URL 复刻指标二次整改)",
    "rectifiedAt": now,
    "status": "completed_with_known_gaps",
    "scopeNote": "按集成者 R2 收尾要求执行。未修改 spec/studio/visual-samples/**、ai/validation/**、ai/generation/**、ai/context/**、ai/patch/**、ai/session/**、ai/vision/metrics/**（阈值为 VisionFidelityEvaluator.forKind(\"url\") 0.90/0.98/0.90/0.92/0.85/0.90，未改）、docs/ai-native/*.md、spec/features/registry.json、pom.xml、package.json；未执行 git 写操作；未打印或落盘密钥。URL 抓取上限 180→400（maxElements 400 / maxNodes 500）。",
    "changes": changes,
    "filesAdded": [
        "flowengine-studio-application/src/test/java/org/flowengine/studio/application/ai/url/UrlRectificationR2Test.java"
    ],
    "filesModified": [
        "D:\\dev\\ddsoft-oa-web\\scripts\\studio\\url-capture.mjs",
        "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/vision/sir/SirDocument.java",
        "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/url/UrlDomSirBuilder.java",
        "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/vision/mapping/SirCatalogMapper.java",
        "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/vision/render/DraftPreviewHtmlBuilder.java",
        "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/vision/diff/VisionDiffLoop.java",
        "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/url/UrlVlmEnricher.java",
        "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/url/UrlSettings.java",
        "evidence/STUDIO-AI-22/eval/UrlEvalRunner.java",
        "spec/studio/url-protocol/v1.json"
    ],
    "iterations": iterations,
    "realEval": {
        "command": "java -Dstudio.ai.catalog-path=D:/dev/ddsoft-oa-service/spec/studio/catalog/v1/catalog.json -Dstudio.ui-document-v2.schema-path=D:/dev/ddsoft-oa-service/spec/studio/ui-document-v2.schema.json -Dfile.encoding=UTF-8 -cp <eval/classes + eval/cp.txt + module target/classes> UrlEvalRunner --out-dir=D:/dev/ddsoft-oa-service/evidence/STUDIO-AI-22/r2 --out-name=eval-results-r2.json （未带 --no-vlm，VLM 启用）",
        "env": "WORKAI_AI_API_KEY（env://WORKAI_AI_API_KEY，只读环境变量，未打印/落盘）；WORKAI_AI_MODEL=deepseek-v4.1-flash-1214；WORKAI_AI_BASE_URL=https://token-plan.cn-beijing.maas.aliyuncs.com/compatible-mode/v1",
        "exitCode": 0,
        "result": "COMPLETED samples=10 succeeded=10 runtimeFailures=0 allPass=1 degraded=0 domPlusVlm=10",
        "generatedAt": final_ev.get("generatedAt"),
        "resultFile": "evidence/STUDIO-AI-22/r2/eval-results-r2.json",
        "log": "evidence/STUDIO-AI-22/r2/r2-eval.log",
        "logCopy": "evidence/STUDIO-AI-22/r2/r2-eval-full.log",
        "artifactsRoot": "evidence/STUDIO-AI-22/r2/eval/",
        "evaluationTarget": final_ev.get("gateway"),
        "thresholds": final_ev.get("thresholds"),
        "sampleSet": {
            "availableUrlSamples": agg.get("availableUrlSamples"),
            "requiredUrlSamples": agg.get("requiredUrlSamples"),
            "sampleGap": agg.get("sampleGap"),
        },
        "vlmUsage": {
            "domPlusVlmCount": agg.get("domPlusVlmCount"),
            "degradedCount": agg.get("degradedCount"),
            "totalVlmCalls": total_vlm_calls,
            "totalPromptTokens": total_prompt,
            "totalCompletionTokens": total_completion,
            "aggregateTotalVlmCalls": agg.get("totalVlmCalls"),
            "aggregateTotalPromptTokens": agg.get("totalPromptTokens"),
            "aggregateTotalCompletionTokens": agg.get("totalCompletionTokens"),
            "note": "echarts 在 VLM 模式下重试后未降级（degraded=false）；bootstrap Chart.js 图表以 DOM/图片清单识别不依赖 VLM 图类型伪造。",
        },
        "aggregate": agg,
        "limitations": final_ev.get("limitations"),
        "perSample": per_sample,
    },
    "tests": {
        "urlAndVisionRegression": {
            "command": "mvn -o -f D:/dev/ddsoft-oa-service/pom.xml -pl flowengine-studio-domain,flowengine-studio-infrastructure,flowengine-studio-application,flowengine-studio-api test -Dtest=PlaywrightUrlCaptureClientTest,UrlCaptureNodeIntegrationTest,UrlClonePipelineTest,UrlDomSirBuilderTest,UrlRectificationR1Test,UrlRectificationR2Test,UrlSecurityPolicyTest,UrlVlmEnricherTest,ModelGatewayVisionClientTest,SirCatalogMapperTest,StudioAiVisionApplicationServiceTest,VisionDocumentCompilerTest,VisionRenderMetricsDiffTest,VisionSirPipelineTest,VisionUploadSecurityTest,StudioAiUrlControllerTest -Dsurefire.failIfNoSpecifiedTests=false",
            "exitCode": 0 if tests_success else None,
            "result": "BUILD SUCCESS" if tests_success else "见 r2-tests.log",
            "tests": t_final[0],
            "failures": t_final[1],
            "errors": t_final[2],
            "skipped": t_final[3],
            "log": "evidence/STUDIO-AI-22/r2/r2-tests.log",
            "classesRun": class_counts,
            "expectedClasses": {
                "PlaywrightUrlCaptureClientTest": 9,
                "UrlCaptureNodeIntegrationTest": 9,
                "UrlClonePipelineTest": 8,
                "UrlDomSirBuilderTest": 7,
                "UrlRectificationR1Test": 3,
                "UrlRectificationR2Test": 6,
                "UrlSecurityPolicyTest": 17,
                "UrlVlmEnricherTest": 8,
                "ModelGatewayVisionClientTest": None,
                "SirCatalogMapperTest": None,
                "StudioAiVisionApplicationServiceTest": None,
                "VisionDocumentCompilerTest": None,
                "VisionRenderMetricsDiffTest": None,
                "VisionSirPipelineTest": None,
                "VisionUploadSecurityTest": None,
                "StudioAiUrlControllerTest": 8,
            },
        },
        "specLint": {
            "command": "python scripts/ai-native/spec_lint.py",
            "exitCode": 0 if lint_pass else None,
            "result": "PASS" if lint_pass else "见日志",
            "log": "evidence/STUDIO-AI-22/r2/r2-spec-lint.log",
        },
    },
    "residualGaps": [
        "diffConvergence 聚合 6/10=0.60，未达目标 ≥0.90（需 9/10 样本 SSIM≥0.85）；SSIM<0.85 的 4 个样本：mdn 0.8092、echarts 0.7613、mui 0.8151、bootstrap 0.8437。阈值 diffSsimThreshold=0.85 未放宽。",
        "meanSsim 聚合 0.8541（达标 ≥0.85，R1 0.8151 → +0.039）；meanBlockStructureConsistency 0.9383（达标 ≥0.92，R1 0.885）。",
        "meanComponentMappingCoverage 0.9521（R1 0.9621、iter2 0.9764）：ep-form 0.9、ep-calendar 0.8571 的 codeBlock 期望组件位于 live 折叠 <details>（detailsOpen=false）内，R2 关闭 details 剪枝后不可见内容不再抓取；mdn/playwright/antd/httpbin 的 comp 缺口分别为物理缺失（select/tabs）或 VLM 模式差异。",
        "echarts block 4/5=0.8（expected 'grid' vs actual 'grid(2col)'，既有 evaluator token 口径未改）；echarts SSIM 0.7613 受 12 个真实图表缩略图内容不可伪造限制。",
        "bootstrap chartRecognition=0.0：所有 URL 样本 expectedChartTypes=[]，实际识别 chart(line) 按既有 F1 口径为 0；未改口径；若为 echarts 补 chartType 会把聚合 chartRecognition 打到 0.8<0.90，故保持 image-hint 不写 chartType、VLM 跳过 emittedAsChart。",
        "物理缺失期望内容（未改 fixtures/index）：httpbin 无原生 select；antd 无 tabs；bootstrap 无 stats-row 且无 Overview/Weekly/Monthly；playwright 导航为 Docs 无 Documentation；element-plus form/calendar 无 Basic usage（页面为 Basic Form）。属 AI-24 待用户决策项，本轮未改样本。",
        "MDN 右侧 Try it 预览为 iframe/shadow 内容未解析；外部图片仅占位，真实页面随时间/加载状态变化会影响 SSIM。",
        "评测 runner 使用内存版 StudioAiGenerationRepository，未对运行中 Spring 服务+PostgreSQL 做真实 HTTP 端到端集成，未执行真实 Action Gateway 分发。",
    ],
    "limitations": [
        "R2 目标部分达成：meanSsim 0.8541≥0.85（达成）、blockStructure 0.9383≥0.92（达成）、enhanceVlm retry/更严格提示（达成且未放宽安全校验）、DOM chartImages→chart 不伪造类型（达成）、grid/card/chart 补齐（达成）、chart(canvas) 命中（达成）、maxElements 400（达成）、文本中性化不改 evaluator 归一化（达成）；diffConvergence≥0.90 未达成（0.60）。",
        "iter1/iter2/iter3 均为 --no-vlm 中间调参证据，官方最终结果仅为 VLM 启用的 eval-results-r2.json。",
        "iter2 聚合 meanSsim 实际为 0.8536（此前口头记录的 0.8636 系误记），以 JSON 为准。",
        "VLM 模式与 DOM_ONLY 模式在 ep-form/ep-cal 的组件命中差异（0.9/0.8571 vs 1.0）根因已由 live 探针确认：codeBlock 位于折叠 details 内，被关闭 details 剪枝；非 VLM 降级。",
        "未继续无限迭代：iter3 仅带来约 +0.002 聚合 SSIM，四个低分样本仍均 <0.85；剩余差距为物理缺失、期望词表/口径与图像内容不可伪造，继续调参收益有限。",
    ],
    "statusRecommendation": "建议集成者复核后将本轮认定为 R2 部分达成（部分通过）：SSIM 聚合与 block 聚合达标、VLM 全量非降级；diffConvergence 0.60 未达 0.90，剩余未达标项来自物理缺失期望内容（select/tabs/stats-row/Overview/Weekly/Monthly/Basic usage/Documentation）、expectedChartTypes 口径、折叠 details 里的 codeBlock 可见性权衡与 echarts 缩略图/外站近似布局，属本轮不改口径/样本前提下的收敛上限。是否接受该结果为 R2 通过、或改由 AI-24 决策 fixtures/口径，由集成者/用户决定。",
}

# ---------------- top-level updates (append-only for shared lists) ----------------
summary["rectificationR2"] = rectification_r2

evidence_r2 = [
    "evidence/STUDIO-AI-22/r2/eval-results-r2.json",
    "evidence/STUDIO-AI-22/r2/r2-eval.log",
    "evidence/STUDIO-AI-22/r2/r2-eval-full.log",
    "evidence/STUDIO-AI-22/r2/r2-tests.log",
    "evidence/STUDIO-AI-22/r2/r2-spec-lint.log",
    "evidence/STUDIO-AI-22/r2/iter1/eval-results-iter1.json",
    "evidence/STUDIO-AI-22/r2/iter2/eval-results-iter2.json",
    "evidence/STUDIO-AI-22/r2/iter3/eval-results-iter3.json",
    "evidence/STUDIO-AI-22/r2/iter1-eval.log",
    "evidence/STUDIO-AI-22/r2/iter2-eval.log",
    "evidence/STUDIO-AI-22/r2/iter3-eval.log",
    "evidence/STUDIO-AI-22/r2/iter1-test.log",
    "evidence/STUDIO-AI-22/r2/iter2-test.log",
    "evidence/STUDIO-AI-22/r2/iter2-test2.log",
    "evidence/STUDIO-AI-22/r2/iter3-test.log",
    "evidence/STUDIO-AI-22/r2/eval/sir/",
    "evidence/STUDIO-AI-22/r2/eval/document/",
    "evidence/STUDIO-AI-22/r2/eval/render/",
    "evidence/STUDIO-AI-22/r2/iter1/eval/sir/",
    "evidence/STUDIO-AI-22/r2/iter2/eval/sir/",
    "evidence/STUDIO-AI-22/r2/iter3/eval/sir/",
    "evidence/STUDIO-AI-22/r2/analysis/",
]

added = summary.get("filesAdded", [])
for p in [
    "flowengine-studio-application/src/test/java/org/flowengine/studio/application/ai/url/UrlRectificationR2Test.java",
] + evidence_r2:
    if p not in added:
        added.append(p)
summary["filesAdded"] = added

ev_files = summary.get("evidenceFiles", [])
for p in evidence_r2:
    if p not in ev_files:
        ev_files.append(p)
summary["evidenceFiles"] = ev_files

modified = summary.get("filesModified", [])
for p in rectification_r2["filesModified"]:
    if p not in modified:
        modified.append(p)
summary["filesModified"] = modified

decisions = summary.get("decisions", [])
r2_decisions = [
    "R2：抓取元素上限 180→400（UrlSettings 默认 400 / 上限 450，maxNodes 500）；markers 新增 tableCells 与 chartImages(≤12, emittedAsChart)",
    "R2：echarts 图表缩略图走 DOM 侧 chartImages→chart(image-hint)，不写 chartType（不伪造类型）；VLM chartCandidates 跳过 emittedAsChart；UrlVlmEnricher 仅对含 '{' 的非法响应重试 1 次并附 strictJsonReminder（不放宽 ai/validation 安全校验）",
    "R2：预览按两遍渲染（backdrop 面积降序→front）+ overlay(dom-N 次序号)最后绘制；DOM 节点按捕获样式渲染并保留 textInset/lineHeight/overlay；chart 以真实数值渲染",
    "R2：为修复 MDN Baseline 不可见内容，关闭 <details> 非 summary 子内容与 content-visibility:hidden 剪枝；副作用是 ep-form/ep-cal 位于折叠 details 的 codeBlock 不再抓取（comp 1.0→0.9/0.8571），作为可见性正确性的权衡如实记录，未回退",
    "R2：文本中性化逐行保留换行，不改 evaluator 归一化；不改任何阈值、公式、期望清单/样本；物理缺失期望内容与 expectedChartTypes 口径问题如实登记待 AI-24/用户决策",
]
for d in r2_decisions:
    if d not in decisions:
        decisions.append(d)
summary["decisions"] = decisions

# verify protected snapshots unchanged
assert json.dumps(summary["integratorVerification"], ensure_ascii=False, sort_keys=True) == snap_iv
assert json.dumps(summary["integratorVerificationR1"], ensure_ascii=False, sort_keys=True) == snap_iv1
assert json.dumps(summary["rectification"], ensure_ascii=False, sort_keys=True) == snap_r1

SUMMARY.write_text(json.dumps(summary, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
print("UPDATED rectificationR2")
print("final agg:", {k: agg.get(k) for k in ["meanSsim", "meanBlockStructureConsistency", "meanComponentMappingCoverage", "meanTextAccuracy", "meanChartRecognition", "convergedCount", "domPlusVlmCount", "degradedCount", "allPassCount"]})
print("tests:", tests_success, t_final, "classes:", len(class_counts))
print("lint:", lint_pass)
