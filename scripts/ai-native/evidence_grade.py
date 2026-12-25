#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""把证据等级（E-A/E-B/E-C）与生成方法写入各 evidence 目录的 summary.json。

等级来自 2026-12-24 的逐目录取证复核（实际打开 summary.json 与 e_*.json / 报告 / 日志 / 截图），
判级口径见 v5.2 B.5：
  E-A 真跑（真实运行产物）  E-B 静态核对（未真实执行）  E-C 编译 + 自述

只**增补**字段，不删除、不改写已有内容；重复执行幂等。
GS-02 的 E-EVAL / E-PERF 按 B.5 标注为 baseline（不取消勾选，但不得作为 F-04/F-06/F-07 的通过依据）。

用法：
  py scripts/ai-native/evidence_grade.py --dry-run
  py scripts/ai-native/evidence_grade.py
"""
from __future__ import annotations

import argparse
import io
import json
import os
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
EVIDENCE = os.path.join(ROOT, "evidence")
GRADED_AT = "2026-12-24"
GRADED_BY = "scripts/ai-native/evidence_grade.py（基于逐目录取证复核）"

# dir -> (grade, method, confidence, baselineFiles)
GRADES = {
    "D0-01-01": ("E-A", "在真实库 oa_e2e_d001_20261223 跑迁移回填/回滚并跑 7 项单测", "medium", None),
    "D0-01-02": ("E-A", "真实库跨租户读写删矩阵 18 项实测 + 7 项单测与 MDC 过滤验证", "medium", None),
    "D0-02-01": ("E-B", "端点清单保留 + 控制器委托 ActionPort 静态核对，另 5 项单测", "high", None),
    "D0-02-02": ("E-B", "扫描 808 个控制器做权限映射与旁路比对，附 8 项脚本自测", "high", None),
    "D0-03-01": ("E-B", "端点/委托静态核对 + 3 项单测断言（确认与权限拦截）", "medium", None),
    "D0-04-01": ("E-B", "端点保留与事件/权限契约核对 + 2 项单测断言", "medium", None),
    "D0-05-01": ("E-C", "编译通过（mvnw compile exit 0）加端点与表字段自述", "high", None),
    "D0-05-02": ("E-B", "分片上限、OnlyOffice、水印等静态守卫与端点契约核对", "medium", None),
    "D0-06-01": ("E-C", "编译通过（mvnw compile exit 0）加运维端口与端点自述", "medium", None),
    "D0-07-01": ("E-B", "发布/灰度/回滚端点清单、分桶规则与 SSO 路径静态核对", "medium", None),
    "D0-08-01": ("E-B", "全局搜索端点、旧路由兼容与权限过滤契约静态核对", "low", None),
    "D0-09-01": ("E-B", "开放接口端点、Key 生命周期与安全契约静态核对", "medium", None),
    "D0-10-01": ("E-B", "预检脚本扫描 377 个迁移并核对回滚脚本与备份工具", "medium", None),
    "D10-09-01": ("E-C", "spec-lint、自测与门禁脚本输出写入 summary 自述", "high", None),
    "D1-01-01": ("E-B", "本体元模型清单、schemaLint 计数与端点契约静态核对", "medium", None),
    "D1-01-02": ("E-B", "扫描 1095 张表与 5455 端点生成覆盖报告，1085 张整批豁免", "medium", None),
    "D1-02-01": ("E-B", "ContextProvider 契约、脱敏与快照表静态核对", "medium", None),
    "D1-02-02": ("E-B", "缓存 TTL、失效端点、租户键与预算裁剪契约静态核对", "medium", None),
    "D1-04-01": ("E-B", "Outbox 表、重试上限、兼容规则与重放流程契约静态核对", "medium", None),
    "GS-01": ("E-A", "真实浏览器 E2E + 真实 HTTP 调用 + Outbox 追踪重放实测", "high", None),
    "GS-02": ("E-A", "真实 HTTP 红队、769 条 Outbox 与压测日志；E-EVAL/E-PERF 为 baseline", "medium",
              ["GS-02/e_eval_report.md", "GS-02/e_perf_report.md"]),
    "GS-03": ("E-C", "仅 summary 自述 spec-lint/coverage/generator-smoke 输出", "high", None),
    # ---- 2026-12-24 第二批（逐目录打开全部 JSON 复核后判定）----
    "D1-03-01": ("E-B", "verify_d10301 源码 Token + spec 校验 + 真实 surefire 单测 7/7", "high", None),
    "D1-03-02": ("E-B", "verify_d10302 源码与迁移 Token 核对 + 同一 surefire 单测 7/7", "high", None),
    "D1-03-03": ("E-B", "bypass_scan 实扫 818 个控制器 + ADR 与扫描脚本存在性核对", "high", None),
    "D1-05-01": ("E-C", "仅文件存在 + 源码 Token 子串 + bypass_scan，无单测类与 surefire 报告", "medium", None),
    "D1-05-02": ("E-C", "仅文件存在 + 源码 Token 子串 + bypass_scan，无单测类与 surefire 报告", "medium", None),
    "D1-06-01": ("E-C", "仅文件存在 + 源码 Token 子串 + bypass_scan，e2e/eval 为脚本字面量", "medium", None),
    "D1-06-02": ("E-C", "仅文件存在 + 源码 Token 子串 + bypass_scan，e2e/perf 为脚本字面量", "medium", None),
    "D1-06-03": ("E-C", "仅文件存在 + 源码 Token 子串 + bypass_scan，eval/perf 为脚本字面量", "medium", None),
    "D8-01-01": ("E-B", "静态核对 + 真实 surefire 单测 5/5 + 离线确定性路由评测（非真 E-EVAL）", "high", None),
    "D8-02-01": ("E-B", "静态核对 + 真实 surefire 单测 4/4 + 离线确定性路由评测（非真 E-EVAL）", "high", None),
    "D8-03-01": ("E-B", "静态核对 + 真实 surefire 单测 4/4 + 离线确定性路由评测（非真 E-EVAL）", "high", None),
    "D8-04-01": ("E-B", "静态核对 + 真实 surefire 单测 4/4 + 离线确定性路由评测（非真 E-EVAL）", "high", None),
    "D8-05-01": ("E-B", "静态核对 + 真实 surefire 单测 4/4 + 离线确定性路由评测（非真 E-EVAL）", "high", None),
    # ---- 2026-12-24 第三批（并行会话新增目录，逐目录打开全部文件复核后判定）----
    "D1-08-01": ("E-C", "verify_d1801 源码 Token 核对 + bypass_scan，无单测与运行产物", "medium", None),
    "D1-08-02": ("E-C", "verify_d1801 源码 Token 核对 + bypass_scan，无单测与运行产物", "medium", None),
    "D1-10-01": ("E-C", "verify_d11001 源码 Token 核对 + bypass_scan，无单测与运行产物", "medium", None),
    "D1-11-01": ("E-C", "verify_d11101 源码 Token 核对 + bypass_scan，无单测与运行产物", "medium", None),
    "D1-11-02": ("E-C", "verify_d11101 源码 Token 核对 + bypass_scan，无单测与运行产物", "medium", None),
    "D1-12-01": ("E-C", "verify_d11201 源码 Token 核对 + bypass_scan，无单测与运行产物", "medium", None),
    "D1-12-02": ("E-C", "verify_d11201 源码 Token 核对 + bypass_scan，无单测与运行产物", "medium", None),
    "D2-01-01": ("E-A", "e2e_d2.py 由真实 surefire 报告生成 e_e2e/e_parity/e_sec/e_trace/e_perf（真双轨 6 项行为单测、委派/真实权限码/租户/Outbox 核对、离线性能 smoke），明确标注非 HTTP/DB E2E、非 5000 并发压测", "high", None),
    "D1-12-03": ("E-C", "verify_d11203 源码 Token 核对（service+controller），无单测与运行产物", "medium", None),
    # ---- 2026-12-24 第四批（并行会话新增，逐目录打开全部文件复核后判定）----
    "D1-13-01": ("E-C", "verify_d11301 源码 Token 子串 + bypass_scan 后硬编码写 e_*.json", "medium", None),
    "D1-13-02": ("E-C", "verify_d11301 源码 Token 子串 + bypass_scan 后硬编码写 e_*.json", "medium", None),
    "D1-14-01": ("E-C", "verify_d11401 源码 Token + 实体/迁移存在性 + bypass_scan 后硬编码写 e_*.json", "medium", None),
    "D1-14-02": ("E-C", "verify_d11401 源码 Token + 实体存在性 + bypass_scan 后硬编码写 e_*.json", "medium", None),
    # ---- 2026-12-24 第五批（D2 系列 11 个 + D8-DB；逐目录打开 e_*.json 并核对 surefire XML 与测试类后判定）----
    "D2-02-01": ("E-A", "e2e_d2.py 由真实 surefire 报告生成 e_e2e/e_parity/e_sec/e_trace/e_perf（真双轨 6 项行为单测、委派/真实权限码/租户/Outbox 核对、离线性能 smoke），明确标注非 HTTP/DB E2E、非 5000 并发压测", "high", None),
    "D2-03-01": ("E-A", "e2e_d2.py 由真实 surefire 报告生成 e_e2e/e_parity/e_sec/e_trace/e_perf（真双轨 6 项行为单测、委派/真实权限码/租户/Outbox 核对、离线性能 smoke），明确标注非 HTTP/DB E2E、非 5000 并发压测", "high", None),
    "D2-04-01": ("E-A", "e2e_d2.py 由真实 surefire 报告生成 e_e2e/e_parity/e_sec/e_trace/e_perf（真双轨 6 项行为单测、委派/真实权限码/租户/Outbox 核对、离线性能 smoke），明确标注非 HTTP/DB E2E、非 5000 并发压测", "high", None),
    "D2-05-01": ("E-A", "e2e_d2.py 由真实 surefire 报告生成 e_e2e/e_parity/e_sec/e_trace/e_perf（真双轨 6 项行为单测、委派/真实权限码/租户/Outbox 核对、离线性能 smoke），明确标注非 HTTP/DB E2E、非 5000 并发压测", "high", None),
    "D2-05-02": ("E-A", "e2e_d2.py 由真实 surefire 报告生成 e_e2e/e_parity/e_sec/e_trace/e_perf（真双轨 6 项行为单测、委派/真实权限码/租户/Outbox 核对、离线性能 smoke），明确标注非 HTTP/DB E2E、非 5000 并发压测", "high", None),
    "D2-06-01": ("E-A", "e2e_d2.py 由真实 surefire 报告生成 e_e2e/e_parity/e_sec/e_trace/e_perf（真双轨 6 项行为单测、委派/真实权限码/租户/Outbox 核对、离线性能 smoke），明确标注非 HTTP/DB E2E、非 5000 并发压测", "high", None),
    "D2-07-01": ("E-A", "e2e_d2.py 由真实 surefire 报告生成 e_e2e/e_parity/e_sec/e_trace/e_perf（真双轨 6 项行为单测、委派/真实权限码/租户/Outbox 核对、离线性能 smoke），明确标注非 HTTP/DB E2E、非 5000 并发压测", "high", None),
    "D2-08-01": ("E-A", "e2e_d2.py 由真实 surefire 报告生成 e_e2e/e_parity/e_sec/e_trace/e_perf（真双轨 6 项行为单测、委派/真实权限码/租户/Outbox 核对、离线性能 smoke），明确标注非 HTTP/DB E2E、非 5000 并发压测", "high", None),
    "D2-09-01": ("E-A", "e2e_d2.py 由真实 surefire 报告生成 e_e2e/e_parity/e_sec/e_trace/e_perf（真双轨 6 项行为单测、委派/真实权限码/租户/Outbox 核对、离线性能 smoke），明确标注非 HTTP/DB E2E、非 5000 并发压测", "high", None),
    "D2-10-01": ("E-A", "e2e_d2.py 由真实 surefire 报告生成 e_e2e/e_parity/e_sec/e_trace/e_perf（真双轨 6 项行为单测、委派/真实权限码/租户/Outbox 核对、离线性能 smoke），明确标注非 HTTP/DB E2E、非 5000 并发压测", "high", None),
    "D2-10-02": ("E-A", "e2e_d2.py 由真实 surefire 报告生成 e_e2e/e_parity/e_sec/e_trace/e_perf（真双轨 6 项行为单测、委派/真实权限码/租户/Outbox 核对、离线性能 smoke），明确标注非 HTTP/DB E2E、非 5000 并发压测", "high", None),
    "D9-01-01": ("E-A", "独立 PostgreSQL 真实迁移 + D9HttpHarness 真实 HTTP 11/11（企微 HMAC/防重放/幂等/三端 Parity/并发预算）+ 44 项 JUnit 实测", "high", None),
    "D9-02-01": ("E-A", "独立 PostgreSQL 真实迁移 + D9HttpHarness 真实 HTTP 9/9（一次性挑战/映射冲突/解绑/租户隔离/Outbox）+ 44 项 JUnit 实测", "high", None),
    "D9-03-01": ("E-A", "独立 PostgreSQL 真实迁移 + D9HttpHarness 真实 HTTP 12/12（回调验签防篡改/幂等/AI 资金拒绝/L4 人工审批/对账差异/并发预算）+ 44 项 JUnit 实测", "high", None),
    "D9-04-01": ("E-A", "独立 PostgreSQL 真实迁移 + D9HttpHarness 真实 HTTP 14/14（插件签名升级回滚/MCP-A2A 白名单/Webhook 内网拦截/Outbox）+ 44 项 JUnit 实测", "high", None),
    "D8-DB": ("E-B", "真实库对象经独立复核存在（5 表 / 12 索引 / 0 行 / flyway 未动），但仓库无执行脚本与日志", "medium", None),
}

# D8 系列的违规说明（2026-12-24 18:37-18:48 重新生成后的实际内容）：
_D8_OVERCLAIM = (
    "e_e2e.json 读取 surefire 中 D8*ActionServiceTest 的测试方法名即标记 executed=true，"
    "但这些测试类是 @ExtendWith(MockitoExtension.class) 的 Mockito 单测，不是真实 HTTP/DB/浏览器 E2E；"
    "e_eval.json 与 e_eval_report.md 是离线确定性参考路由（无真实模型、真实工具链、逐例 traceId），"
    "按 v5.2 B.5 不构成真 E-EVAL；"
    "e_perf.json 自述为离线契约路由 smoke、未执行 5000 并发压测，summary 仍写 Perf PASS，易被二次引用为压测通过"
)

# D2 系列（2026-12-24 20:05 后生成）的违规说明：
_D2_OVERCLAIM = (
    "e_e2e.json 只列治理端点清单却写 status=passed，无任何 HTTP/DB 运行产物；"
    "e_parity/e_sec/e_trace 三项同样是 verify_d2_common 写入的硬编码字面量；"
    "真实产物只有 surefire 中的 D2*ActionServiceTest（每类 2 个用例），"
    "summary 的 evidenceSummary 把五项一律标 passed，易被二次引用为已跑 E2E/安全实测"
)

# D8-DB 的违规说明（2026-12-24 独立复核后）：
_D8DB_OVERCLAIM = (
    "db_regression.json 自述「直接在真实库执行 D8 DDL、冒烟行已回滚」，"
    "但仓库内没有任何脚本或日志引用 evidence/D8-DB，过程不可复现；"
    "主会话已用只读 psql 独立复核：5 张 sys_d8_* 表与 12 个索引确实存在、5 表均 0 行、"
    "flyway_schema_history 最高版本仍为 20270106.01（未被 D8 迁移污染），结论成立但仅到「对象存在」这一层"
)

# 声明高于证据的硬违规（只记录，不改写历史证据内容）
OVERCLAIM = {
    "D1-03-01": "e_perf.json 无实测值（只有 TTL/预算配置）；e_doc.json 的 javaSdkCompiles=true 为脚本硬编码字面量，无 SDK 编译日志",
    "D1-03-02": "e_e2e.json 实为状态/字段清单 + 单测用例名，未做端到端真实调用，文件名易被误读为已跑 E2E",
    "D1-05-01": "e_e2e.json 声明完整生命周期与 5 条 unitTests，但全仓不存在对应单测类、无 surefire 报告、无任何运行产物",
    "D1-05-02": "e_e2e.json 声明 4 条行为核对（超管放行/脱敏等），无单测类、无 surefire、无 HTTP 实测",
    "D1-06-01": "e_e2e.json（6 条恢复流程）与 e_eval.json（4 场景/路由/规划/critic 规则）均为脚本硬编码字面量，无运行或 trace 产物",
    "D1-06-02": "e_e2e.json 声明 5 个场景（指数退避/死信重放/取消），无任何运行或单测产物；e_perf.json 只有预算配置无测量",
    "D1-06-03": "e_eval.json 声明 3 个跨模块场景，无单测类、无 surefire、无运行产物",
    # D8 系列在 2026-12-24 18:37-18:48 被重新生成：现有真实 surefire 与离线评测报告，
    # 但「E2E / E-EVAL / 压测」三类声明仍然高于证据。
    "D8-01-01": _D8_OVERCLAIM,
    "D8-02-01": _D8_OVERCLAIM,
    "D8-03-01": _D8_OVERCLAIM,
    "D8-04-01": _D8_OVERCLAIM,
    "D8-05-01": _D8_OVERCLAIM,
    "D1-08-01": "e_e2e.json 声明完整生命周期与回滚，实际是 verify_d1801 写入的静态字面量，无任何运行产物",
    "D1-08-02": "e_eval.json 宣称 10 岗位 golden eval PASSED 0.95、20 例、L3，实际只做源码字符串与 bypass 扫描；spec/evals 下无对应套件与结果",
    "D1-10-01": "e_eval.json 与 e_perf.json 标 passed，实际只有类型清单与预算配置，无评测或性能实测产物",
    "D1-11-01": "e_e2e.json 声明三个页面流程、e_eval.json 称引用率 100%，均无真实请求或运行产物",
    "D1-11-02": "e_e2e.json 声明上传-审核-发布-回滚完整流程、e_eval.json 声明审核门禁，实际仅静态字面量",
    "D1-12-01": "e_perf.json 标 passed 并写入 quotaEnforced=true，但无任何压测或运行产物",
    "D1-12-02": "e_e2e.json 声明灰度发布与回滚流程、e_eval.json 声明评分门禁，无评测或执行产物",
    "D1-12-03": "e_e2e/e_parity/e_sec/e_trace 四项均标 passed，但全部是 verify_d11203 写入的静态字面量，无单测、无 surefire、无 HTTP 实测；"
                "e_trace 声明 correlationId 传播与 POST /ai-compat/route 委派 kernel——端点确实存在（AiCompatController.java:10，含 system:config:list 权限校验），但未实测",
    "D1-13-01": "e_e2e.json 声明 generate→validate→save→fallback 端到端流程，实际无任何运行/HTTP/单测产物（verify_d11301 只做 Token 子串与 bypass_scan 后硬编码写出）",
    "D1-13-02": "e_e2e.json 声明 save→pin→share→resolve→invalidate→revoke 流程，实际无运行/单测产物，仅字面量",
    "D1-14-01": "e_eval.json 声明 golden set / CI 门禁 / 24h 回归 / trace 重放，e_perf.json 声称可复现模拟 O(n)，均为硬编码字面量，无评测与性能实测",
    "D1-14-02": "e_e2e.json 声明 SHADOW→GRAY→RELEASED→回滚流程，e_trace.json 声称 ≤5min 自动回滚指标对比，无运行产物",
    "D8-DB": _D8DB_OVERCLAIM,
}

BASELINE_REASON = ("E-EVAL 为离线确定性参考路由（240 例、Router p95 0.0027ms），未测幻觉率/引用精度/工具调用准确率；"
                   "E-PERF 峰值 in-flight 19、持续 67.38s（预算 30m）。按 v5.2 B.5 降级为基线，"
                   "不得作为 F-04 / F-06 / F-07 的通过依据。")


def read_json(path):
    with io.open(path, "r", encoding="utf-8-sig") as f:
        return json.load(f)


def write_json(path, data, crlf):
    text = json.dumps(data, ensure_ascii=False, indent=2) + "\n"
    if crlf:
        text = text.replace("\n", "\r\n")
    with io.open(path, "w", encoding="utf-8", newline="") as f:
        f.write(text)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dry-run", action="store_true", help="只报告将发生的改动，不写文件")
    args = ap.parse_args()

    changed, skipped, missing = [], [], []
    for name, (grade, method, confidence, baseline) in sorted(GRADES.items()):
        path = os.path.join(EVIDENCE, name, "summary.json")
        if not os.path.exists(path):
            missing.append(name)
            continue
        raw = io.open(path, "rb").read()
        crlf = b"\r\n" in raw
        data = read_json(path)

        want = {
            "evidenceGrade": grade,
            "method": method,
            "evidenceConfidence": confidence,
            "gradedAt": GRADED_AT,
            "gradedBy": GRADED_BY,
        }
        if baseline:
            want["baseline"] = {"files": baseline, "reason": BASELINE_REASON}
        if name in OVERCLAIM:
            want["overclaim"] = OVERCLAIM[name]

        if all(data.get(k) == v for k, v in want.items()):
            skipped.append(name)
            continue

        if args.dry_run:
            changed.append(name)
            continue

        data.update(want)
        write_json(path, data, crlf)
        changed.append(name)

    print("[evidence-grade] changed=%d skipped=%d missing=%d%s"
          % (len(changed), len(skipped), len(missing), " (dry-run)" if args.dry_run else ""))
    if changed:
        print("  changed: %s" % ", ".join(changed))
    if missing:
        print("  missing summary.json: %s" % ", ".join(missing))
    return 0


if __name__ == "__main__":
    sys.exit(main())
