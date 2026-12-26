#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""W0-06：把 B.3.1 的三态判定回写到每张 D1 任务卡末尾。

用法：py scripts/ai-native/_w006_writeback.py [--dry-run]

约束：插入的文本不得包含 evidence_claim_check.TASK_CARD_PATTERNS 的关键词
（E2E / 端到端 / 评测 / Golden Set / 压测 / 并发 / 真机 / 真实模型），
否则会改变任务卡声明的证据维度，进而改变 claim-check 结论。
"""
from __future__ import annotations

import io
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DOC = ROOT / "doc" / "03-指南" / "20261224-AI原生重构总体方案与可执行架构规范-v5.2.md"

FORBIDDEN = re.compile(r"E-E2E|\bE2E\b|端到端|评测|Golden\s*Set|E-EVAL|压测|并发|真机|真实模型",
                       re.IGNORECASE)

# task -> (三态判定, 复用来源, 不重建声明)  —— 与 B.3.1 表逐行一致
ANNOTATIONS: dict[str, tuple[str, str, str]] = {
    "D1-01-01": ("新建", "spec/ontology/** 静态文件", "只建元模型、注册 API、版本与影响分析，不重写业务对象定义"),
    "D1-01-02": ("复用", "scripts/ai-native/{inventory,coverage,object_coverage}.py、sys_menu、Flyway 表", "盘点口径由 W0-03 统一，不另起一套"),
    "D1-02-01": ("新建", "现有页面上下文拼装 + 知识/记忆拼装", "新建权限裁剪、Token 预算与可回放，不重写页面上下文采集"),
    "D1-02-02": ("新建", "D1-02-01 产物", "只做缓存/预算/失效，不改上下文语义"),
    "D1-03-01": ("复用 + 合轨", "OaActionGateway、OaActionGatewayImpl、ActionGatewayActionService、spec/actions", "不新建网关；缺口是契约与运行时映射（W0-01）与 invokeAction 零业务调用点"),
    "D1-03-02": ("复用 + 契约化", "AiApprovalAppService 审批拦截、AiChatEngine 工具循环", "风险分级与幂等以契约字段为准，不在执行器里另写一套判定"),
    "D1-03-03": ("复用", "现有 Controller + 网关、scripts/ai-native/bypass_scan.py", "不改旧 Controller 对外行为，只把写操作改走领域服务"),
    "D1-04-01": ("新建", "未见统一 Outbox（现状待核）", "新建 Outbox/Registry/回放，不替换既有消息通道"),
    "D1-05-01": ("新建", "现有 ACL 规则表 + 执行器内判定", "新建 DSL/版本/冲突检测/决策日志，ACL 作为输入而非被替换"),
    "D1-05-02": ("契约化", "现有角色 / 菜单 / 部门数据权限", "保留原权限配置页面；前端隐藏不得作为安全边界"),
    "D1-06-01": ("复用", "AiWorkflowEngine（30+ 节点）、AiChatEngine（function calling 工具循环）", "不新建编排内核（P-2），只补预算、取消、升级"),
    "D1-06-02": ("复用 + 补齐", "D1-06-01 产物", "不重写状态机"),
    "D1-06-03": ("复用 + 补齐", "D1-06-01 产物 + 现有 Agent 注册", "不新建 Agent 通信协议"),
    "D1-08-01": ("复用", "现有 Agent CRUD / 发布 / 质量用例 / 技能", "补预算与 KPI 强约束，不改 Agent 数据模型"),
    "D1-08-02": ("复用 + 补齐", "D1-08-01 产物", "岗位说明书是新增文档，不是新增运行时"),
    "D1-10-01": ("新建", "现有两套记忆 fe_ai_memory、sys_memory_entry", "新建统一 Memory Fabric；两套存量必须先合流，不允许第三套并存"),
    "D1-11-01": ("复用（必须换检索底座）", "AiKnowledgeRetriever 解析 / 分块 / 混合检索 / 可见范围 / 引用", "不重写解析与分块；现状为每库扫 3000 块的内存扫描，须切 pgvector ANN（W0-04）"),
    "D1-11-02": ("复用 + 补齐", "D1-11-01 产物", "不新建知识审核流"),
    "D1-12-01": ("复用 + 补齐", "现有 OpenAI 兼容网关 + 用量与成本接口", "不新建模型网关；补重试、限流、超时与多协议抽象"),
    "D1-12-02": ("复用 + 补齐", "现有 Prompt / Skill 管理", "不新建版本存储"),
    "D1-12-03": ("提到 Wave 0'", "—", "不是 D1 末尾任务，作为 Wave 0' 回归项"),
    "D1-13-01": ("契约化 + 新建（修正 B.3 原判定）", "后端 spec/ui/*.json(32) 与 /ui-schema/*、/ai-compat/* 接口已存在", "B.3 原判「复用」与实测不符：前端对 ui-schema / ai-compat / uiSchemaId 零命中、32 份契约仅 1 份 fallback 存在、页面动作桥仅 2 页、navigate 无白名单与权限校验；渲染器、白名单与页面动作注册按新建处理，见 W0-09"),
    "D1-13-02": ("契约化 + 新建", "D1-13-01 产物", "依赖 D1-13-01，不单独开工"),
    "D1-14-01": ("复用 + 进 CI", "现有离线用例集 / 批次 / 版本对比、scripts/ai-native/{eval_d8,eval_gs02,eval_gate}.py", "不新建评分框架；缺口是门禁进 CI（W0-10）与需要模型凭据的那一半"),
    "D1-14-02": ("复用 + 补齐", "D1-14-01 产物", "不新建发布通道"),
}

CARD_RE = re.compile(r"^- \[([ xX])\] \*\*([A-Za-z0-9][A-Za-z0-9-]*)\b")


def main() -> int:
    dry = "--dry-run" in sys.argv
    text = io.open(str(DOC), encoding="utf-8").read()
    lines = text.split("\n")

    # 先自检标注文本不引入禁用关键词
    for task, (state, source, boundary) in ANNOTATIONS.items():
        line = "  复用判定（W0-06）：%s｜复用来源：%s｜不重建声明：%s（详见 B.3.1）" % (state, source, boundary)
        hit = FORBIDDEN.search(line)
        if hit:
            print("[w006] 标注含禁用关键词 %r（%s），会改变 claim-check 声明维度" % (hit.group(0), task))
            return 1

    inserted, skipped = [], []
    out: list[str] = []
    i = 0
    while i < len(lines):
        line = lines[i]
        out.append(line)
        m = CARD_RE.match(line)
        if not m:
            i += 1
            continue
        task = m.group(2)
        if task not in ANNOTATIONS:
            i += 1
            continue
        # 找到本卡块结尾（空行 / 下一个卡片 / 标题 / ---）
        j = i + 1
        block_end = i
        while j < len(lines):
            nxt = lines[j]
            if nxt.strip() == "" or CARD_RE.match(nxt) or nxt.startswith("#") or nxt.startswith("---"):
                break
            block_end = j
            j += 1
        # 追加本卡剩余行
        for k in range(i + 1, block_end + 1):
            out.append(lines[k])
        block_text = "\n".join(lines[i:block_end + 1])
        if "复用判定（W0-06）" in block_text:
            skipped.append(task)
        else:
            state, source, boundary = ANNOTATIONS[task]
            out.append("  复用判定（W0-06）：%s｜复用来源：%s｜不重建声明：%s（详见 B.3.1）"
                       % (state, source, boundary))
            inserted.append(task)
        i = block_end + 1

    print("[w006] inserted=%d skipped=%d total=%d" % (len(inserted), len(skipped), len(ANNOTATIONS)))
    if inserted:
        print("[w006] inserted: %s" % ", ".join(inserted))
    if skipped:
        print("[w006] already present: %s" % ", ".join(skipped))
    missing = [t for t in ANNOTATIONS if t not in inserted and t not in skipped]
    if missing:
        print("[w006] 未找到任务卡：%s" % ", ".join(missing))
        return 1
    if dry:
        print("[w006] dry-run，未写盘")
        return 0

    io.open(str(DOC), "w", encoding="utf-8", newline="\n").write("\n".join(out))
    print("[w006] written %s" % DOC)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
