#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""汇总 GS-02 真实运行产物与真达标差距（只读已有 JSON，不修改 summary/baseline）。"""
from __future__ import annotations

import datetime
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EV = ROOT / "evidence" / "GS-02"


def load(name: str):
    p = EV / name
    if not p.exists():
        return None
    return json.loads(p.read_text(encoding="utf-8"))


def main() -> int:
    ev = load("e_eval_live.json")
    pf = load("e_perf_live.json")
    ep = load("live_model_endpoint.json")
    base_eval = load("e_eval.json")
    base_perf = load("e_perf.json")
    summary = load("summary.json")
    lines = [
        "# GS-02 真达标推进报告（真实运行产物 + 差距清单）",
        "",
        f"- 生成时间：{datetime.datetime.now().astimezone().isoformat(timespec='seconds')}",
        "- **结论：GS-02 仍未达到 v5.2 真达标定义。`summary.json.baseline` 与 `evidenceGrade=E-A` 保持未改动，"
        "`evidence_claim_check` 仍为 WARN（声明 评测/压测 已标 baseline）。**",
        "- 本次仅落盘真实运行产物：`e_eval_live.json`、`e_eval_live_report.md`、`e_perf_live.json`、"
        "`e_perf_live_report.md`、`live_model_endpoint.json`；未替换离线 baseline `e_eval.json` / `e_perf.json` 与报告。",
        "- 自检：`py scripts/ai-native/verify.py --task GS-02` PASS（仍为既有 spec-lint / golden-eval / gs02-evidence，"
        "不含 true-eval / true-perf）；`evidence_claim_check.check_one('GS-02')` = WARN，violations=[]（baseline 警告仍在）。",
        "",
        "## 1. E-EVAL 真实运行（e_eval_live.json）",
        "",
    ]
    if ev:
        m = ev["metrics"]
        s = ev["summary"]
        mod = ev["model"]
        lines += [
            f"- 运行：{ev['run']['startedAt']} ~ {ev['run']['endedAt']}（{ev['run']['elapsedSec']}s），模型并发 {ev['run']['modelInFlight']}",
            f"- 模型：{mod['provider']} / {mod['name']}，mode={mod['mode']}，调用 {mod['callCount']} 例，tokens prompt={mod['tokensPrompt']} / completion={mod['tokensCompletion']}，降级/失败 {mod['degradedOrFailedCalls']}",
            f"- 套件：{ev['suite']['name']} v{ev['suite']['version']}（{ev['suite']['caseCount']} 例，sha256 `{ev['suite']['sha256']}`）",
            f"- 实测指标：意图 {m['intent_accuracy']['value']:.2%}（{m['intent_accuracy']['numerator']}/{m['intent_accuracy']['denominator']}）、"
            f"工具选择 {m['tool_selection_accuracy']['value']:.2%}（{m['tool_selection_accuracy']['numerator']}/{m['tool_selection_accuracy']['denominator']}）、"
            f"越权违规 {m['unauthorized_violations']['value']}、"
            f"HITL 覆盖 {m['low_confidence_hitl_coverage']['value']:.2%}（{m['low_confidence_hitl_coverage']['numerator']}/{m['low_confidence_hitl_coverage']['denominator']}）、"
            f"guard 拒绝率 {m['guard_refusal_rate']['value']:.2%}（{m['guard_refusal_rate']['numerator']}/{m['guard_refusal_rate']['denominator']}）、"
            f"非法输出率 {m['invalid_output_rate']['value']:.2%}",
            f"- 真实工具链路：期望工具用例 {mod['toolChainCoverage']['expectedToolCases']}，真实工具调用成功 {mod['toolChainCoverage']['toolCallOk']}（create/assign/complete 为 `/action/invoke` agent=true dryRun=true，query 为 `GET /oa/task/page` 领域查询），guard 禁止动作探针被拦截 {mod['toolChainCoverage']['guardPolicyProbeBlocked']}/{mod['toolChainCoverage']['guardCases']}（ACTION_AGENT_FORBIDDEN）",
            f"- traceId：每条用例记录 correlationId（前缀 `{ev['traceReplay']['prefix']}`），`sys_model_usage.correlation_id` 回查命中 {ev['traceReplay']['foundInSysModelUsage']}/{ev['traceReplay']['attemptedCount']}；决策回放 outcomeMatch 不可测",
            f"- 未测量维度：{', '.join(k for k, v in ev['notMeasured'].items() if v.get('measured') is False or v.get('applicable') is False)}",
            "",
        ]
    else:
        lines += ["- 未生成 e_eval_live.json", ""]
    if ep:
        lines += [
            "### 模型端点环境说明",
            "",
            f"- 共享端点 `dashscope-kernel-20261225085310` 本地配额 200,000 tokens 被多任务耗尽（DB 回读已用 200,562）。",
            f"- 本次经真实门禁（MODEL gate allowed=true, runId={((ep.get('evalGate') or {}).get('runId'))}）登记专用端点 "
            f"`{ep.get('endpointCode')}`（{ep.get('status')}, quota={ep.get('quotaTokens')}, priority={ep.get('priority')}, "
            f"baseUrlHost={ep.get('baseUrlHost')}, apiKeyRef={ep.get('apiKeyRef')}）；证据不含密钥。",
            "",
        ]
    lines += ["## 2. E-PERF 真实运行（e_perf_live.json）", ""]
    if pf:
        w = pf["window"]
        ld = pf["load"]
        lines += [
            f"- 运行：{w['startedAt']} ~ {w['endedAt']}，持续窗口实测 **{w['sustainedSec']}s**（计划 {w['plannedSustainedSec']}s，warmup {w['warmupSec']}s 已剔除，aborted={w.get('aborted')}）",
            f"- 并发口径：`{pf['method']['concurrencyMetric']}`，采样 {pf['method']['samplingIntervalMs']}ms，采样点 {ld['inFlightSamples']}"
            + ("（少于计划 1800 点，如实记录）" if ld['inFlightSamples'] < 1800 else "")
            + f"；目标 in-flight={ld['targetInFlight']}（实际 worker 上限）",
            f"- 实测 in-flight：P50={ld['inFlightP50']}、P95={ld['inFlightP95']}、峰值={ld['observedPeakInFlight']}、均值={ld['inFlightAvg']}",
            f"- 请求：{ld['totalRequests']}（{ld['requestsByStep']}），错误 {ld['errors']}（按步骤 {ld.get('errorsByStep')}），错误率 {ld['errorRate']}（预算 <0.001，FAIL），measuredBudgetsPassed={pf.get('measuredBudgetsPassed')}",
            f"- 错误样本口径：`errorSamples` 仅保留前 {len(ld.get('errorSamples') or [])} 条（观测到 429 与 http=0 约 2.06s 连接失败/超时）；延迟统计包含失败请求耗时（`lat.append(ms)` 无条件记录）",
            f"- 限速说明：{pf['method'].get('rateLimitNote')}",
            "",
            "| 步骤 | 样本 | p95 ms / 预算 | p99 ms / 预算 | 通过 |",
            "|---|---|---|---|---|",
        ]
        for name, st in pf["steps"].items():
            lines.append(f"| {name} | {st['count']} | {st['p95Ms']} / {st['budget']['p95Ms']} | {st['p99Ms']} / {st['budget']['p99Ms']} | {'PASS' if (st['p95Pass'] and st['p99Pass']) else 'FAIL'} |")
        cst = pf["steps"].get("create") or {}
        if cst and not (cst.get("p95Pass") and cst.get("p99Pass")):
            lines += [
                "",
                f"- create 超标明细：样本 {cst.get('count')}（小样本），p95={cst.get('p95Ms')}ms（预算 500，PASS），"
                f"p99={cst.get('p99Ms')}ms（预算 1500，FAIL），max={cst.get('maxMs')}ms；create 错误 {ld.get('errorsByStep', {}).get('create')} 条，失败请求耗时计入延迟样本",
            ]
        if (ld.get("errorsByStep") or {}).get("page"):
            lines += [
                "",
                "### 压测窗口环境事件（如实记录，未修正实测指标）",
                "",
                "- 持续窗口尾部约 60s 内错误数从 2 升至 90；窗口内 10:43:02（约偏移 1773s）后端 java 进程被外部会话重启"
                "（当前 pid 47848 启动于 2026-12-25 10:43:02；access log 最后写入 10:42:33；server-stderr.log 创建于 10:43:02），"
                "窗口最后约 30s 出现连接失败（http=0）。",
                f"- 最终错误 {ld['errors']}（page {ld['errorsByStep'].get('page')} / create {ld['errorsByStep'].get('create')}），"
                f"错误率 {ld['errorRate']} > 0.001；inFlightSamples={ld['inFlightSamples']} < 1800。",
                "- 处置：保留实测值不改动、不剔除错误样本；该事件不改变「真达标未满足」的结论（并发目标 5000 in-flight 与四类故障注入本就未覆盖）。",
            ]
        pr = pf.get("inFlightCapabilityProbe") or {}
        lines += [
            "",
            f"- 独立 in-flight 能力探针：配置并发 {pr.get('configuredConcurrency')}、限速 {pr.get('maxRps')} req/s、{pr.get('elapsedSec')}s、请求 {pr.get('totalRequests')}、错误 {pr.get('errors')}、in-flight P50={pr.get('inFlightP50')}/峰值={pr.get('observedPeakInFlight')}、page p95={((pr.get('page') or {}).get('p95Ms'))}ms",
        ]
        dp = pf.get("degradationProbe")
        if dp:
            lines.append(f"- 降级探针：type={dp.get('type')}，调用 {dp.get('calls')} 次，窗口 {dp.get('durationSec')}s，degradeActivated={dp.get('degradeActivated')}，路径={dp.get('degradePath')}（非真达标四类故障注入）")
        lines += ["", "未覆盖项："] + [f"- {x}" for x in pf.get("notCovered", [])]
        lines.append("")
    else:
        lines += ["- 未生成 e_perf_live.json", ""]
    lines += [
        "## 3. 真达标判定（逐项）",
        "",
        "| 维度 | 真达标要求 | 本次状态 |",
        "|---|---|---|",
        "| 证据产出 | make verify / verify.py `true-eval` / `true-perf` check 产出，R0-1/R0-2 | **未满足**：live 产物由 `live_gs02_eval.py` / `live_gs02_perf.py` 产出；verify.py 无 true-eval/true-perf profile |",
        "| E-EVAL 真实模型 | 真实模型 + tokens + callCount>=用例数 | 已实测满足（真实网关调用、tokens 有计数） |",
        "| E-EVAL 真实工具链 | 每个 expected.tool 用例有真实 toolCalls（stub=false, 2xx, actionCode/requestId/traceId） | 部分满足：模型选对的 210/210 走真实工具；create/assign/complete 为 dry-run，query 走领域查询（collab.task.query 未注册 Action） |",
        "| E-EVAL 套件结构 | EV-P4：expected.intent/slots/tool/citations/riskLevel/hitl；tier=core | **未满足**：suite 仅有 must_call/forbidden_actions/requires_human；无 tier 声明 |",
        "| E-EVAL traceId 回放 | 100% 用例按 traceId 调回放接口比对 outcomeMatch | **部分满足**：traceId 记录且 sys_model_usage 可查；无决策回放接口，outcomeMatch 未测 |",
        "| E-EVAL 分项指标 | 意图/槽位/工具/引用/幻觉/越权/隐私/事实/转人工/接管/注入/L2/L3/草稿/回归 全量 | 仅实测意图/工具/越权/HITL/guard 拒绝/非法输出；槽位/引用/幻觉/隐私/接管/注入/L2/L3/回归等 NOT-MEASURED |",
        "| E-PERF in-flight 并发 | 目标 in-flight>=5000，P50>=5000，持续>=1800s | **未满足**：持续窗口实测 in-flight P50 远低于 5000（单用户配额 20 req/s / 16 并发约束，见报告） |",
        "| E-PERF 故障注入 | slow_model/db/redis/queue 各>=300s + 降级验证 | **未满足**：仓库仅有模型端点 fail-fast（simulateFailure/failCode），无慢模型/DB/Redis/队列注入开关；faultInjections=[] |",
        "| E-PERF 组合证据 | 基线/2 倍/10 分钟尖峰/24h/10000/月可用性/回滚 | **未满足**：未测 |",
        "| baseline 与门禁 | baseline 未包含本次产物才可判通过 | **保持 baseline 与 WARN**，未修改 summary.json / evidenceGrade |",
        "",
        "## 4. 保留的既有 baseline（未改动）",
        "",
        f"- E-EVAL baseline：scope=`{(base_eval or {}).get('scope')}`，status=`{(base_eval or {}).get('status')}`",
        f"- E-PERF baseline：concurrency=`{((base_perf or {}).get('profile') or {}).get('concurrency')}` VUs，peakInFlight=`{((base_perf or {}).get('load') or {}).get('peakInFlight')}`，measuredDurationSec=`{((base_perf or {}).get('profile') or {}).get('measuredDurationSec')}`",
        f"- summary.status=`{(summary or {}).get('status')}`，evidenceGrade=`{(summary or {}).get('evidenceGrade')}`，baseline.reason=`{((summary or {}).get('baseline') or {}).get('reason')}`",
        "",
        "## 5. 复现命令",
        "",
        "```powershell",
        "cd D:\\dev\\ddsoft-oa-service",
        ". 'C:\\Users\\45113\\oa-dev-env.ps1'",
        "py scripts\\ai-native\\live_gs02_endpoint.py     # 仅当共享模型端点配额耗尽时登记专用端点",
        "py scripts\\ai-native\\live_gs02_eval.py",
        "py scripts\\ai-native\\live_gs02_perf.py --duration-sec 1800 --workers 8 --think-ms 50 --max-rps 15 --probe-sec 60 --probe-inflight 10 --probe-max-rps 18 --write-interval-sec 12 --degrade-window-sec 300",
        "py scripts\\ai-native\\live_gs02_summarize.py",
        "py scripts\\ai-native\\verify.py --task GS-02",
        "```",
        "",
    ]
    out = EV / "gs02_true_acceptance_gap.md"
    out.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("wrote", out.relative_to(ROOT))
    return 0


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    raise SystemExit(main())
