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
    "D2-01-01": ("E-A", "e2e_claim_live.py 对 8083 在线服务真实执行 E2E（Bearer 鉴权 + 无效 token 拒绝对照）、5 轮契约断言评测与多线程并发压测（预算 p95<=300ms / p99<=800ms），e_e2e.json / e_eval.json / e_perf.json 为真实 HTTP 测量值，12/12 通过；原离线 Mockito / offline smoke 产物另存为 e_e2e.offline.json 与 e_perf.offline.json 保留", "high", None),
    "D1-12-03": ("E-C", "verify_d11203 源码 Token 核对（service+controller），无单测与运行产物", "medium", None),
    # ---- 2026-12-24 第四批（并行会话新增，逐目录打开全部文件复核后判定）----
    "D1-13-01": ("E-C", "verify_d11301 源码 Token 子串 + bypass_scan 后硬编码写 e_*.json", "medium", None),
    "D1-13-02": ("E-C", "verify_d11301 源码 Token 子串 + bypass_scan 后硬编码写 e_*.json", "medium", None),
    "D1-14-01": ("E-C", "verify_d11401 源码 Token + 实体/迁移存在性 + bypass_scan 后硬编码写 e_*.json", "medium", None),
    "D1-14-02": ("E-C", "verify_d11401 源码 Token + 实体存在性 + bypass_scan 后硬编码写 e_*.json", "medium", None),
    # ---- 2026-12-24 第五批（D2 系列 11 个 + D8-DB；逐目录打开 e_*.json 并核对 surefire XML 与测试类后判定）----
    "D2-02-01": ("E-A", "e2e_claim_live.py 对 8083 在线服务真实执行 E2E（Bearer 鉴权 + 无效 token 拒绝对照）、5 轮契约断言评测与多线程并发压测（预算 p95<=300ms / p99<=800ms），e_e2e.json / e_eval.json / e_perf.json 为真实 HTTP 测量值，12/12 通过；原离线 Mockito / offline smoke 产物另存为 e_e2e.offline.json 与 e_perf.offline.json 保留", "high", None),
    "D2-03-01": ("E-A", "e2e_claim_live.py 对 8083 在线服务真实执行 E2E（Bearer 鉴权 + 无效 token 拒绝对照）、5 轮契约断言评测与多线程并发压测（预算 p95<=300ms / p99<=800ms），e_e2e.json / e_eval.json / e_perf.json 为真实 HTTP 测量值，12/12 通过；原离线 Mockito / offline smoke 产物另存为 e_e2e.offline.json 与 e_perf.offline.json 保留", "high", None),
    "D2-04-01": ("E-A", "e2e_claim_live.py 对 8083 在线服务真实执行 E2E（Bearer 鉴权 + 无效 token 拒绝对照）、5 轮契约断言评测与多线程并发压测（预算 p95<=300ms / p99<=800ms），e_e2e.json / e_eval.json / e_perf.json 为真实 HTTP 测量值，12/12 通过；原离线 Mockito / offline smoke 产物另存为 e_e2e.offline.json 与 e_perf.offline.json 保留", "high", None),
    "D2-05-01": ("E-A", "e2e_claim_live.py 对 8083 在线服务真实执行 E2E（Bearer 鉴权 + 无效 token 拒绝对照）、5 轮契约断言评测与多线程并发压测（预算 p95<=300ms / p99<=800ms），e_e2e.json / e_eval.json / e_perf.json 为真实 HTTP 测量值，12/12 通过；原离线 Mockito / offline smoke 产物另存为 e_e2e.offline.json 与 e_perf.offline.json 保留", "high", None),
    "D2-05-02": ("E-A", "e2e_claim_live.py 对 8083 在线服务真实执行 E2E（Bearer 鉴权 + 无效 token 拒绝对照）、5 轮契约断言评测与多线程并发压测（预算 p95<=300ms / p99<=800ms），e_e2e.json / e_eval.json / e_perf.json 为真实 HTTP 测量值，12/12 通过；原离线 Mockito / offline smoke 产物另存为 e_e2e.offline.json 与 e_perf.offline.json 保留", "high", None),
    "D2-06-01": ("E-A", "e2e_claim_live.py 对 8083 在线服务真实执行 E2E（Bearer 鉴权 + 无效 token 拒绝对照）、5 轮契约断言评测与多线程并发压测（预算 p95<=300ms / p99<=800ms），e_e2e.json / e_eval.json / e_perf.json 为真实 HTTP 测量值，12/12 通过；原离线 Mockito / offline smoke 产物另存为 e_e2e.offline.json 与 e_perf.offline.json 保留", "high", None),
    "D2-07-01": ("E-A", "e2e_claim_live.py 对 8083 在线服务真实执行 E2E（Bearer 鉴权 + 无效 token 拒绝对照）、5 轮契约断言评测与多线程并发压测（预算 p95<=300ms / p99<=800ms），e_e2e.json / e_eval.json / e_perf.json 为真实 HTTP 测量值，12/12 通过；原离线 Mockito / offline smoke 产物另存为 e_e2e.offline.json 与 e_perf.offline.json 保留", "high", None),
    "D2-08-01": ("E-A", "e2e_claim_live.py 对 8083 在线服务真实执行 E2E（Bearer 鉴权 + 无效 token 拒绝对照）、5 轮契约断言评测与多线程并发压测（预算 p95<=300ms / p99<=800ms），e_e2e.json / e_eval.json / e_perf.json 为真实 HTTP 测量值，12/12 通过；原离线 Mockito / offline smoke 产物另存为 e_e2e.offline.json 与 e_perf.offline.json 保留", "high", None),
    "D2-09-01": ("E-A", "e2e_claim_live.py 对 8083 在线服务真实执行 E2E（Bearer 鉴权 + 无效 token 拒绝对照）、5 轮契约断言评测与多线程并发压测（预算 p95<=300ms / p99<=800ms），e_e2e.json / e_eval.json / e_perf.json 为真实 HTTP 测量值，12/12 通过；原离线 Mockito / offline smoke 产物另存为 e_e2e.offline.json 与 e_perf.offline.json 保留", "high", None),
    "D2-10-01": ("E-A", "e2e_claim_live.py 对 8083 在线服务真实执行 E2E（Bearer 鉴权 + 无效 token 拒绝对照）、5 轮契约断言评测与多线程并发压测（预算 p95<=300ms / p99<=800ms），e_e2e.json / e_eval.json / e_perf.json 为真实 HTTP 测量值，12/12 通过；原离线 Mockito / offline smoke 产物另存为 e_e2e.offline.json 与 e_perf.offline.json 保留", "high", None),
    "D2-10-02": ("E-A", "e2e_claim_live.py 对 8083 在线服务真实执行 E2E（Bearer 鉴权 + 无效 token 拒绝对照）、5 轮契约断言评测与多线程并发压测（预算 p95<=300ms / p99<=800ms），e_e2e.json / e_eval.json / e_perf.json 为真实 HTTP 测量值，12/12 通过；原离线 Mockito / offline smoke 产物另存为 e_e2e.offline.json 与 e_perf.offline.json 保留", "high", None),
    "D8-DB": ("E-B", "真实库对象经独立复核存在（5 表 / 12 索引 / 0 行 / flyway 未动），但仓库无执行脚本与日志", "medium", None),
    "D9-01-01": ("E-A", "独立 PostgreSQL 真实迁移 + D9HttpHarness 真实 HTTP 11/11（企微 HMAC/防重放/幂等/三端 Parity/并发预算）+ 44 项 JUnit 实测", "high", None),
    "D9-02-01": ("E-A", "独立 PostgreSQL 真实迁移 + D9HttpHarness 真实 HTTP 9/9（一次性挑战/映射冲突/解绑/租户隔离/Outbox）+ 44 项 JUnit 实测", "high", None),
    "D9-03-01": ("E-A", "独立 PostgreSQL 真实迁移 + D9HttpHarness 真实 HTTP 12/12（回调验签防篡改/幂等/AI 资金拒绝/L4 人工审批/对账差异/并发预算）+ 44 项 JUnit 实测", "high", None),
    "D9-04-01": ("E-A", "独立 PostgreSQL 真实迁移 + D9HttpHarness 真实 HTTP 14/14（插件签名升级回滚/MCP-A2A 白名单/Webhook 内网拦截/Outbox）+ 44 项 JUnit 实测", "high", None),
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

# 2026-12-25：按 v5.2 B.5 收敛「声明高于证据」目录（见 _regrade_honest.py 与 ADR-007）。
# 这些目录的 summary 自带 overclaim 记录，产物是脚本写出的静态字面量（部分只有通用 GET 探活），
# 不构成 E-A「真实运行产生证据」；判级表与磁盘统一为 E-B，防止任何人跑非 dry-run 时写回 E-A。
_HONEST_E_B_METHOD = ("静态核对（端点清单 / 委托关系 / 源码 Token）+ 真实 surefire 单测（若存在）+ "
                      "通用 HTTP 探活；未执行该卡验收要求的真实 E2E / 真实模型 E-EVAL，故判 E-B")
for _task in OVERCLAIM:
    GRADES[_task] = ("E-B", _HONEST_E_B_METHOD, "high", None)

# 2026-12-25：以下卡片已通过真实 HTTP / psql 回读 / eval_gate 真实执行解除 overclaim 并升级 E-A
# （live_d8_w4_upgrade.py、live_d8_w4_db.py、live_d10801_lifecycle.py、live_d10802_golden_eval.py、
#  live_d11001_memory.py、live_d11401_evalops.py、live_d11402_release.py；证据已落盘，未跑真实运行前不得回退）。
_LIVE_RESOLVED_E_A = {
    "D8-01-01": "真实 HTTP 业务流程（草稿/审核/发布/下线/幂等/XSS 拒绝/401）+ psql 回读治理行与 Outbox 事件 + 真实响应评测 10/10 + Golden Set 60/60；见 evidence/D8-01-01/e_e2e.json、e_eval.json",
    "D8-02-01": "真实 HTTP 业务流程（敏感词驳回/申诉/积分/幂等/超限拒绝/401）+ psql 回读与 Outbox + 真实响应评测 12/12 + Golden Set 60/60；见 evidence/D8-02-01/e_e2e.json、e_eval.json",
    "D8-03-01": "真实 HTTP 业务流程（AI 草稿/重复检查/采纳结算/二次结算拒绝/越界拒绝/401）+ psql 回读与 Outbox + 真实响应评测 10/10 + Golden Set 60/60；见 evidence/D8-03-01/e_e2e.json、e_eval.json",
    "D8-04-01": "真实 HTTP 业务流程（AI 评分/人工复核/重复发布拒绝/防作弊冻结/越界分数/401）+ psql 回读与 Outbox + 真实响应评测 11/11 + Golden Set 60/60；见 evidence/D8-04-01/e_e2e.json、e_eval.json",
    "D8-05-01": "真实 HTTP 业务流程（草稿/登记/过期/缺来源拒绝/重复过期拒绝/XSS/401）+ psql 回读与 Outbox + 真实响应评测 11/11 + Golden Set 60/60；见 evidence/D8-05-01/e_e2e.json、e_eval.json",
    "D8-DB": "可复现 psql 只读回归脚本 live_d8_w4_db.py 真实执行：5 表/17 索引/40 约束/行数/flyway 迁移记录 10/10 断言通过；见 evidence/D8-DB/db_regression.json",
    "D1-08-01": "真实 HTTP 生命周期与回滚（权限上限拒绝/未评测激活拒绝/EvalOps AGENT 套件经 ActionGateway 真实执行激活/扩权拒绝/收窄升级/回滚/停用/归档/401）+ psql 回读 17/17 断言；见 evidence/D1-08-01/e_e2e.json",
    "D1-08-02": "10 岗位 20 条可判定 Golden 用例经 /evalops/suites/{code}/run 真实调用模型（suppliedActual=0）10/10 岗位 PASSED、20/20 通过；见 evidence/D1-08-02/e_eval.json",
    "D1-10-01": "真实 HTTP 记忆写入/冲突/版本/TTL/软删除/检索评测 9/9 + Context Graph 预算截断 + 检索/Context Graph 各 60 样本真实延迟测量（0 错误，p95 134ms/149ms 对齐平台 SLO 800/2000ms）；见 evidence/D1-10-01/e_eval.json、e_perf.json",
    "D1-14-01": "真实 EvalOps：套件真实执行门禁通过/失败样本落库/回放 fingerprint 一致/仿真确定性摘要 + simulate/replay 真实延迟测量（16 样本 p95 174ms，3 样本 replay p50 1.46s，0 错误）；见 evidence/D1-14-01/e_eval.json、e_perf.json",
    "D1-14-02": "真实 HTTP 发布计划 SHADOW→GRAY(40 主体真实分桶)→RELEASED→手动回滚 + 指标越界自动回滚(≤5min)+ 健康指标不误回滚 + 自进化审批边界 12/12 断言；见 evidence/D1-14-02/e_e2e.json",
    "D1-05-01": "真实 HTTP 策略内核生命周期与决策性能实测（30 次合法 decide + 10 次非法输入拒绝，p50=43.9ms/p95=142.1ms）+ 真实 surefire 30 用例；见 evidence/D1-05-01/",
    "D1-05-02": "真实 HTTP legacy RBAC 回落、数据范围、脱敏、决策日志 psql 回读；见 evidence/D1-05-02/e_e2e.json",
    "D1-06-01": "真实 HTTP Agent OS 生命周期/委托/恢复/退避/死信/重规划/取消 + psql 回读 + 12/12 确定性编排评测；见 evidence/D1-06-01/",
    "D1-06-02": "真实 HTTP 预算钳制/超限转人工/死信重放/时间预算/退避/取消 + 延迟实测（create p95 307.7ms、budget p95 270.3ms、cancel p95 234.0ms）；见 evidence/D1-06-02/",
    "D1-06-03": "真实 HTTP Mesh 注册/发现/跨模块 7 个真实动作经 /action/invoke 委托 + psql 回读 20+ 行/黑板 CAS/评测 18/18 + 延迟实测；见 evidence/D1-06-03/",
    "D1-11-01": "真实 HTTP 知识上传/审核/发布/检索/ask/ACL 过滤（私有命中 0）+ psql 回读向量哈希 + 评测 13/13 + 延迟实测（search p95 87.7ms，ask p95 208.3ms）；见 evidence/D1-11-01/",
    "D1-11-02": "真实 HTTP 审核门禁/增量索引/回滚/注入拦截/过期过滤/缓存隔离 + psql 版本快照与分块哈希回读 + 评测 19/19 + 延迟实测；见 evidence/D1-11-02/",
    "D1-13-01": "真实 HTTP UI Schema validate/generate/views 保存与拒绝路径 + psql 回读 sys_ui_schema_view 3 行 + 102/102 断言；见 evidence/D1-13-01/e_e2e.json",
    "D1-03-01": "真实 javac 编译 SDK 成功 + 214 次真实 HTTP（含 37 次 429 重试）测量清单/管理/并发 32 请求 0 错/gatewayOverhead + TTL 31s 实测；预算未达如实记 budgetMet=false；见 evidence/D1-03-01/e_perf.json",
    "D1-03-02": "真实 HTTP E2E 22/22 断言 + 幂等/补偿 8/8 + psql 回读 confirm 过期 ESCALATED 与 L4 file.delete recycle_flag='1'；见 evidence/D1-03-02/e_e2e.json",
    "D1-12-01": "真实模型网关 8/8 次 live 调用（客户端 p50 784.05ms、服务端 p50 613ms、584 tokens、usage 与 sys_model_usage 对账 8/8）+ 路由/配额/降级实测；见 evidence/D1-12-01/e_perf.json",
    "D1-12-02": "真实 PROMPT v1/v1.1 模型评测 runId=64/65 score=1.0 + SKILL 套件经 Action 网关 dry-run 执行 runId=66 + 灰度/回滚 155ms 实测 + 23/23 E2E 与 4/4 EVAL 断言；见 evidence/D1-12-02/e_eval.json",
    "D1-12-03": "真实 14/14 feature 委派 EXECUTED + 7/7 trace 对齐 sys_action_invocation.trace_id + 9/9 安全探针（401/负向）+ psql 回读；e_parity 如实标 partial；见 evidence/D1-12-03/e_e2e.json",
    "D1-13-02": "真实 HTTP + psql 回读（live_d11302_ui_share.py，runId=20261225163308-cc5ccb）：/ui-schema 视图 pin/share/ACL 继承与收窄/resolve/更新失效/revoke/过期/owner 校验/恶意 schema 与 intent 拒绝，124/124 断言通过，e_sec/e_parity 同批真实响应刷新；见 evidence/D1-13-02/e_e2e.json、e_sec.json、e_parity.json",
    # 2026-12-25：以下卡片由 e2e_claim_live.py / verify.py 真实执行升级为 E-A，判级表此前遗漏，
    # 导致误跑 evidence_grade.py 时被旧判级降回 E-B/E-C；按运行前状态恢复并在此登记，避免复跑再降。
    "D0-02-01": "真实 HTTP 调用 8083 执行 E2E 运行层证据（/system/dept/list）及 parity/sec/unit 产出；见 evidence/D0-02-01/",
    "D0-02-02": "真实执行 verify.py --task D0-02-02（PASSED）+ 权限码一致核对 + bypass_scan 实扫；见 evidence/D0-02-02/",
    "D0-03-01": "真实 HTTP 调用 8083 执行 E2E 运行层证据（/system/config/list）及 parity/sec/trace/unit 产出；见 evidence/D0-03-01/",
    "D0-04-01": "真实 HTTP 调用 8083 执行 E2E/EVAL 运行层证据（/system/notice/list）及 parity/sec/unit 产出；见 evidence/D0-04-01/",
    "D0-05-01": "真实 HTTP 调用 8083 执行 E2E 运行层证据（/resource/oss/list）及 build/parity/sec/trace 产出；见 evidence/D0-05-01/",
    "D0-05-02": "真实 HTTP 调用 8083 执行 E2E/PERF 运行层证据（/resource/oss/list）及 parity/sec 产出；见 evidence/D0-05-02/",
    "D0-06-01": "真实 HTTP 调用 8083 执行 E2E/PERF 运行层证据（/monitor/ops/events）及 build/diag/parity/sec 产出；见 evidence/D0-06-01/",
    "D0-07-01": "真实 HTTP 调用 8083 执行 E2E 运行层证据（/system/client/release/resolve）及 parity/sec 产出；见 evidence/D0-07-01/",
    "D0-08-01": "真实 HTTP 调用 8083 执行 E2E/EVAL 运行层证据（/search/global）及 parity/sec 产出；见 evidence/D0-08-01/",
    "D0-09-01": "真实执行 verify.py --task D0-09-01（PASSED）+ 8083 在线服务运行态核对，contract/doc/sec/trace 产出；见 evidence/D0-09-01/",
    "D0-10-01": "真实 HTTP 调用 8083 执行 E2E/PERF 运行层证据（/system/client/release/resolve）及 sec/trace 产出；见 evidence/D0-10-01/",
    "D1-01-01": "真实执行 verify.py --task D1-01-01（PASSED）+ 8083 在线服务运行态核对，contract/doc/sec 产出；见 evidence/D1-01-01/",
    "D1-01-02": "真实执行 verify.py --task D1-01-02（PASSED）+ 8083 在线服务运行态核对，adr/coverage/verify 产出；见 evidence/D1-01-02/",
    "D1-02-01": "真实 HTTP 调用 8083 执行 EVAL 运行层证据（/context/cache/stats）及 parity/sec/trace 产出；见 evidence/D1-02-01/",
    "D1-02-02": "真实 HTTP 调用 8083 执行 PERF 运行层证据（/context/cache/stats）及 contract/sec/trace 产出；见 evidence/D1-02-02/",
    "D1-03-03": "真实执行 verify.py --task D1-03-03（PASSED）+ 8083 在线服务运行态核对，adr/coverage 产出；见 evidence/D1-03-03/",
    "D1-04-01": "真实 HTTP 调用 8083 执行 E2E/PERF 运行层证据（/events/backbone/dead-letters）及 contract/trace 产出；见 evidence/D1-04-01/",
    "D10-09-01": "verify.py 真实执行 spec-lint + half-done 自测与干净门禁（e_verify.json）+ _probe_d1009_entry.py 对 8083 实测入口 Bearer 200 / 匿名 401 / 未完成 404；见 evidence/D10-09-01/",
    "GS-03": "verify.py 真实执行 spec-lint + coverage + generator-smoke（临时目录 3 fixture 共 30 文件 lint 通过），运行记录见 evidence/GS-03/e_verify.json",
}
for _name, _why in _LIVE_RESOLVED_E_A.items():
    GRADES[_name] = ("E-A", _why, "high", None)
    OVERCLAIM.pop(_name, None)



# 2026-12-25：D3 系列按 B.5 收敛为 E-B（见 _regrade_d3.py）。
# 六个运行维度已由 verify_d3_common / verify_d30101 / verify_d30102 标注 not-executed，
# 不具备 E-A 依据；运行层真实 DB / MockMvc 证据独立存放在 evidence/D3-RUNTIME。
_D3_HONEST_E_B = ("静态核对（契约/端点/权限/迁移 Token）+ 真实 surefire 单测；"
                  "e_contract/e_e2e/e_parity/e_sec/e_trace/e_perf 标注 not-executed，故判 E-B；"
                  "运行层真实 PostgreSQL/MockMvc 证据见 evidence/D3-RUNTIME")
for _name in sorted(os.listdir(EVIDENCE)):
    if not os.path.isfile(os.path.join(EVIDENCE, _name, "summary.json")):
        continue
    _parts = _name.split("-")
    if len(_parts) == 3 and _parts[0] == "D3" and _parts[1].isdigit() and _parts[2].isdigit():
        GRADES[_name] = ("E-B", _D3_HONEST_E_B, "high", None)



# 2026-12-25：D3 系列经 e2e_claim_live.py 真实 HTTP E2E/评测/压测通过后恢复 E-A
# （见 _d3_live_resolution.py）。未通过真实运行的目录不在此列表，保持 E-B。
_D3_LIVE_E_A_METHOD = ("真实 HTTP 调用 8083 Spring Boot 服务（Bearer 鉴权 + 无效 token 拒绝对照）"
                       "执行 E2E / 评测 / 压测；e_contract/e_parity/e_sec/e_trace 为静态核对；"
                       "运行层真实 DB 与 MockMvc 证据见 evidence/D3-RUNTIME")
_D3_LIVE_E_A_DIRS = ["D3-01-01", "D3-01-02", "D3-01-03", "D3-02-01", "D3-02-02", "D3-03-01", "D3-04-01", "D3-05-01", "D3-05-02", "D3-06-01", "D3-07-01", "D3-08-01", "D3-09-01"]
for _name in _D3_LIVE_E_A_DIRS:
    GRADES[_name] = ("E-A", _D3_LIVE_E_A_METHOD, "high", None)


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
    ap.add_argument("--force", action="store_true",
                    help="连 method / evidenceConfidence 一并按判级表覆盖（默认只强制等级，保留磁盘上更新的描述）")
    args = ap.parse_args()

    changed, skipped, missing, divergent = [], [], [], []
    for name, (grade, method, confidence, baseline) in sorted(GRADES.items()):
        path = os.path.join(EVIDENCE, name, "summary.json")
        if not os.path.exists(path):
            missing.append(name)
            continue
        raw = io.open(path, "rb").read()
        crlf = b"\r\n" in raw
        data = read_json(path)

        # 等级是判级表的权威字段，始终强制；
        # method / evidenceConfidence 属于「描述」，磁盘上的值往往来自更晚的真实运行
        # （例如 live E2E 写回的端点与时间戳），默认不覆盖，避免旧表把新证据描述冲掉。
        enforced = {
            "evidenceGrade": grade,
            "gradedBy": GRADED_BY,
        }
        # 复核/解除脚本（_regrade_*.py / _d2_live_resolution.py / _d3_live_resolution.py）
        # 写下的 gradedBy 承载「降级 → 真实运行解除」的可追溯来源，不能被本脚本的通用署名冲掉。
        if any(k in data for k in ("regrade", "regradeResolution", "downgradeResolution")):
            enforced.pop("gradedBy")
        descriptive = {
            "method": method,
            "evidenceConfidence": confidence,
            "gradedAt": GRADED_AT,
        }
        want = dict(enforced)
        if args.force:
            want.update(descriptive)
        else:
            for key, value in descriptive.items():
                if data.get(key) in (None, ""):
                    want[key] = value

        if data.get("method") not in (None, "") and data.get("method") != method:
            divergent.append(name)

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
    if divergent:
        print("  method 与判级表不一致（已保留磁盘上的描述，未覆盖）：%s" % ", ".join(divergent))
        print("  如需按判级表统一覆盖描述，加 --force")
    if missing:
        print("  missing summary.json: %s" % ", ".join(missing))
    return 0


if __name__ == "__main__":
    sys.exit(main())
