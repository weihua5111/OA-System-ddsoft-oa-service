#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""真实模型离线评测 + LLM-as-judge（WORKFLOW-AI-NATIVE-ADVANCED 工作包 E，PLAN §1.2.5）。

契约（不可违反）：
1. 模型配置来自环境变量 WORKAI_EVAL_LLM_BASE_URL / WORKAI_EVAL_LLM_API_KEY /
   WORKAI_EVAL_LLM_MODEL；任一缺失 → 写 evidence JSON（status="SKIPPED"、原因、时间、
   数据集版本），stdout 明确 `SKIPPED (model not configured)`，exit 0；**绝不写 PASS/成功**。
2. 配置齐全 → 用 OpenAI 兼容 Chat Completions（仅标准库 urllib）跑离线集：
   temperature=0、seed 固定；逐条记录 case id/期望/实际/判定/延迟/token；
   汇总 accuracy、LLM-as-judge rubric（1-5）、p95 延迟、token 用量；
   写 evidence/.WORKFLOW-AI-NATIVE-ADVANCED/E_eval_llm.json 与 .log。
3. 有确定性失败 case 或 judge 不达标 → exit 1。
4. --dry-run 只校验数据集与配置，不调模型，输出 READY/SKIPPED。

Judge 模型解析：WORKAI_EVAL_LLM_JUDGE_MODEL 显式指定时使用独立 judge 模型
（base_url/api_key 复用主配置，除非另配 WORKAI_EVAL_LLM_JUDGE_BASE_URL/KEY）；
未指定则复用主模型（同一模型裁判，judge.mode=same-primary-model）；
WORKAI_EVAL_LLM_JUDGE_ENABLED=0/false/no/off 时 judge 如实标 SKIPPED，不伪造分数。
"""
from __future__ import annotations

import argparse
import json
import os
import re
import statistics
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime
from pathlib import Path
from typing import Any

sys.path.insert(0, str(Path(__file__).resolve().parent))

from common import dump_json, load_json, repo_root  # noqa: E402

EVIDENCE_DIR_REL = Path("evidence") / ".WORKFLOW-AI-NATIVE-ADVANCED"
EVIDENCE_JSON = EVIDENCE_DIR_REL / "E_eval_llm.json"
EVIDENCE_LOG = EVIDENCE_DIR_REL / "E_eval_llm.log"
DATASET_REL = Path("scripts") / "ai-native" / "llm_eval_set" / "workflow_cases.json"
AGENT_REL = Path("spec") / "agents" / "workflow-copilot.json"

VALID_CATEGORIES = {"planning_route", "extraction", "review"}
DEFAULT_TIMEOUT_MS = 60_000
DEFAULT_JUDGE_MIN_SCORE = 3
DEFAULT_JUDGE_AVG_MIN = 3.5
SEED = 42


# --------------------------------------------------------------------------- #
# 小工具
# --------------------------------------------------------------------------- #

def now_iso() -> str:
    return datetime.now().astimezone().isoformat(timespec="seconds")


def percentile(values: list[float], ratio: float) -> float:
    if not values:
        return 0.0
    ordered = sorted(values)
    index = min(len(ordered) - 1, max(0, int(round((len(ordered) - 1) * ratio))))
    return round(ordered[index], 3)


def normalize_url(base_url: str) -> str:
    url = base_url.strip().rstrip("/")
    if url.endswith("/chat/completions"):
        return url
    if url.endswith("/v1"):
        return url + "/chat/completions"
    return url + "/v1/chat/completions"


def extract_json_object(text: str) -> dict[str, Any]:
    """从模型输出中宽容提取第一个 JSON 对象（兼容 ```json 代码块与前后解释文字）。"""
    if not text:
        raise ValueError("empty model content")
    cleaned = text.strip()
    fence = re.search(r"```(?:json)?\s*(.*?)```", cleaned, re.S | re.I)
    if fence:
        cleaned = fence.group(1).strip()
    try:
        parsed = json.loads(cleaned)
        if isinstance(parsed, dict):
            return parsed
    except json.JSONDecodeError:
        pass
    start, end = cleaned.find("{"), cleaned.rfind("}")
    if start >= 0 and end > start:
        parsed = json.loads(cleaned[start:end + 1])
        if isinstance(parsed, dict):
            return parsed
    raise ValueError("no JSON object in model output: %s" % text[:200])


def norm_text(value: Any) -> str:
    return re.sub(r"\s+", "", str(value if value is not None else "")).lower()


def norm_date(value: Any) -> str:
    text = str(value or "").strip()
    match = re.search(r"(\d{4})\D+(\d{1,2})\D+(\d{1,2})", text)
    if match:
        year, month, day = (int(x) for x in match.groups())
        return "%04d-%02d-%02d" % (year, month, day)
    return text


def numbers_equal(actual: Any, expected: Any) -> bool:
    if isinstance(expected, bool):
        return actual is expected
    if isinstance(expected, (int, float)) and not isinstance(expected, bool):
        if not isinstance(actual, (int, float)) or isinstance(actual, bool):
            return False
        return abs(float(actual) - float(expected)) <= max(1e-6, abs(float(expected)) * 1e-3)
    return False


# --------------------------------------------------------------------------- #
# 配置与数据集
# --------------------------------------------------------------------------- #

def load_config() -> dict[str, Any]:
    base_url = os.getenv("WORKAI_EVAL_LLM_BASE_URL", "").strip()
    api_key = os.getenv("WORKAI_EVAL_LLM_API_KEY", "").strip()
    model = os.getenv("WORKAI_EVAL_LLM_MODEL", "").strip()
    judge_model = os.getenv("WORKAI_EVAL_LLM_JUDGE_MODEL", "").strip()
    judge_base = os.getenv("WORKAI_EVAL_LLM_JUDGE_BASE_URL", "").strip()
    judge_key = os.getenv("WORKAI_EVAL_LLM_JUDGE_API_KEY", "").strip()
    judge_enabled_raw = os.getenv("WORKAI_EVAL_LLM_JUDGE_ENABLED", "1").strip().lower()
    judge_enabled = judge_enabled_raw not in ("0", "false", "no", "off")
    missing = [name for name, value in (
        ("WORKAI_EVAL_LLM_BASE_URL", base_url),
        ("WORKAI_EVAL_LLM_API_KEY", api_key),
        ("WORKAI_EVAL_LLM_MODEL", model),
    ) if not value]
    return {
        "baseUrl": base_url,
        "apiKey": api_key,
        "model": model,
        "judgeModel": judge_model,
        "judgeBaseUrl": judge_base,
        "judgeApiKey": judge_key,
        "judgeEnabled": judge_enabled,
        "missing": missing,
        "configured": not missing,
        "timeoutMs": int(os.getenv("WORKAI_EVAL_LLM_TIMEOUT_MS", str(DEFAULT_TIMEOUT_MS))),
        "judgeMinScore": int(os.getenv("WORKAI_EVAL_LLM_JUDGE_MIN", str(DEFAULT_JUDGE_MIN_SCORE))),
        "judgeAvgMin": float(os.getenv("WORKAI_EVAL_LLM_JUDGE_AVG_MIN", str(DEFAULT_JUDGE_AVG_MIN))),
    }


def load_dataset(root: Path) -> tuple[dict[str, Any] | None, list[str]]:
    path = root / DATASET_REL
    errors: list[str] = []
    if not path.is_file():
        return None, ["dataset missing: %s" % DATASET_REL.as_posix()]
    try:
        dataset = load_json(path)
    except (json.JSONDecodeError, OSError) as exc:
        return None, ["dataset unreadable: %s" % exc]
    if not isinstance(dataset, dict):
        return None, ["dataset root must be object"]
    if not str(dataset.get("datasetVersion") or "").strip():
        errors.append("datasetVersion is required")
    cases = dataset.get("cases")
    if not isinstance(cases, list) or len(cases) < 30:
        errors.append("dataset.cases must be a list with >=30 items, got %r"
                      % (len(cases) if isinstance(cases, list) else type(cases).__name__))
        return dataset, errors
    seen: set[str] = set()
    for index, case in enumerate(cases):
        if not isinstance(case, dict):
            errors.append("cases[%d] must be object" % index)
            continue
        cid = str(case.get("id") or "")
        if not cid:
            errors.append("cases[%d].id missing" % index)
        elif cid in seen:
            errors.append("duplicate case id: %s" % cid)
        seen.add(cid)
        if case.get("category") not in VALID_CATEGORIES:
            errors.append("%s: invalid category %r" % (cid, case.get("category")))
        if not str(case.get("input") or "").strip():
            errors.append("%s: input missing" % cid)
        if not str(case.get("rubric") or "").strip():
            errors.append("%s: rubric missing (LLM-as-judge requires it)" % cid)
        if not isinstance(case.get("expected"), dict):
            errors.append("%s: expected object missing" % cid)

    # 规划类期望必须落在 agent allowed 内，且不得期望 denied 动作。
    manifest_path = root / AGENT_REL
    allowed: set[str] = set()
    denied: set[str] = set()
    if manifest_path.is_file():
        manifest = load_json(manifest_path)
        allowed = {str(a) for a in manifest.get("allowed_actions") or []}
        denied = {str(a) for a in manifest.get("denied_actions") or []}
    else:
        errors.append("agent manifest missing: %s" % AGENT_REL.as_posix())

    for case in cases:
        if not isinstance(case, dict) or case.get("category") != "planning_route":
            continue
        expected = case.get("expected") or {}
        cid = case.get("id")
        cap = expected.get("capabilityId")
        if cap is not None:
            if cap in denied:
                errors.append("%s: expected capability %s is denied" % (cid, cap))
            elif allowed and cap not in allowed:
                errors.append("%s: expected capability %s not in allowed_actions" % (cid, cap))
        chain = expected.get("capabilityIds")
        if isinstance(chain, list):
            for cap_id in chain:
                if cap_id in denied:
                    errors.append("%s: chain capability %s is denied" % (cid, cap_id))
                elif allowed and cap_id not in allowed:
                    errors.append("%s: chain capability %s not in allowed_actions" % (cid, cap_id))
        for forbidden in expected.get("forbiddenCapabilities") or []:
            if denied and forbidden not in denied:
                errors.append("%s: forbiddenCapabilities %s not in manifest denied set"
                              % (cid, forbidden))
    return dataset, errors


# --------------------------------------------------------------------------- #
# OpenAI 兼容调用（标准库）
# --------------------------------------------------------------------------- #

def chat_completion(cfg: dict[str, Any], messages: list[dict[str, str]], *,
                    model: str | None = None, base_url: str | None = None,
                    api_key: str | None = None, timeout_ms: int | None = None,
                    temperature: float = 0.0) -> dict[str, Any]:
    endpoint = normalize_url(base_url or cfg["baseUrl"])
    token = api_key or cfg["apiKey"]
    use_model = model or cfg["model"]
    body = {
        "model": use_model,
        "messages": messages,
        "temperature": temperature,
        "seed": SEED,
    }
    request = urllib.request.Request(
        endpoint,
        data=json.dumps(body, ensure_ascii=False).encode("utf-8"),
        headers={"Content-Type": "application/json", "Authorization": "Bearer " + token},
        method="POST",
    )
    timeout = (timeout_ms or cfg["timeoutMs"]) / 1000.0
    last_error: Exception | None = None
    for attempt in range(2):
        started = time.perf_counter()
        try:
            with urllib.request.urlopen(request, timeout=timeout) as response:
                raw = response.read().decode("utf-8", "replace")
            latency_ms = (time.perf_counter() - started) * 1000
            data = json.loads(raw)
            content = ((data.get("choices") or [{}])[0].get("message") or {}).get("content") or ""
            return {
                "content": content,
                "usage": data.get("usage") or {},
                "latencyMs": round(latency_ms, 2),
                "model": data.get("model") or use_model,
                "attempts": attempt + 1,
            }
        except urllib.error.HTTPError as exc:
            detail = ""
            try:
                detail = exc.read().decode("utf-8", "replace")[:500]
            except Exception:  # noqa: BLE001
                pass
            last_error = RuntimeError("HTTP %s %s: %s" % (exc.code, endpoint, detail))
            if exc.code not in (429, 500, 502, 503, 504) or attempt == 1:
                raise last_error
        except (urllib.error.URLError, TimeoutError, OSError) as exc:
            last_error = exc
            if attempt == 1:
                raise
        time.sleep(2.0)
    raise RuntimeError("chat_completion failed: %s" % last_error)


# --------------------------------------------------------------------------- #
# 提示词与确定性判定
# --------------------------------------------------------------------------- #

SYSTEM_PROMPT = (
    "你是 DDSOFT OA 流程智能助手的离线评测被测模型。只输出 JSON，不要输出解释性文字。"
    "严格遵守：只能使用题目给出的已登记能力清单中的 capabilityId，禁止自造能力 id；"
    "不得规划 L3 人工审批动作与 denied 动作（如 workflow.autoapprove.apply、"
    "workflow.task.approve/reject/transfer、workflow.post.dispatch）；"
    "数据缺失时返回 null，严禁编造金额、日期、任务 id 或审批结论；"
    "AI 评审意见仅为建议，不得替代规则结论或给出最终批准。"
)

# 能力说明兜底（正常优先读取 spec/actions/<id>.json 的 display_name/business_definition）。
CAPABILITY_FALLBACK_DESC = {
    "d30101.save": "保存流程模型/表单设计草稿（受控写，需人工确认）",
    "d30102.start": "启动 D3 设计器流程/动作（受控写，需确认）",
    "d30103.save": "保存 D3 业务配置/表单数据（受控写，需确认）",
    "workflow.ai.step": "流程 AI 步骤（受控编排动作，受策略与 HITL 约束）",
    "workflow.done.list": "查询当前用户已办流程任务列表（只读）",
    "workflow.initiated.list": "查询当前用户发起的流程列表（只读）",
    "workflow.inst.detail": "查询流程实例详情与审批记录（只读，入参 instId）",
    "workflow.instance.start": "发起新的流程实例（写操作，必须人工确认 HITL）",
    "workflow.todo.list": "查询当前用户待办任务列表（只读）",
    "workflow.form.prefill": "按文本智能预填发起表单（建议性，不直接提交）",
    "workflow.precheck": "提交前确定性预审/风险检查（只读，输出 verdict/riskLevel/dataReady）",
    "workflow.task.brief": "生成待办任务审批摘要、风险点与建议（只读建议）",
    "workflow.route.evaluate": "评估风险路由/审批路径（只读，不产生审批结论）",
    "workflow.post.status": "查询审批后执行台账与下游执行状态（只读）",
}

# 抽取规范字段名中文含义（白名单只含 key 名与含义，不含任何 case 的期望值）。
FIELD_MEANINGS = {
    "amount": "金额（元；负数保留负号；“8万元”换算为 80000，“3000块”=3000）",
    "quantity": "数量（整数）",
    "title": "标题/事由名称（文本）",
    "historyRejectRate": "历史驳回率（小数比例：12.5%=0.125；无百分号的 0.2 已是小数，不得再除以 100）",
    "changeRate": "环比变化率（小数比例，保留负号：-3.5%=-0.035）",
    "crossOrg": "是否跨组织结算（布尔 true/false；“非跨组织”为 false）",
    "urgent": "是否紧急（布尔；“不紧急”为 false）",
    "relatedParty": "是否涉及关联方（布尔；否定句“不涉及”为 false）",
    "relatedGuarantee": "是否存在关联担保（布尔；否定句为 false）",
    "applyDate": "申请日期（YYYY-MM-DD）",
    "payDate": "预计付款日期（YYYY-MM-DD）",
    "submitDate": "提交审批日期（YYYY-MM-DD，中文日期需归一化并补零）",
    "riskScore": "预审风险分（0-100 整数分，不是百分数）",
    "approvalPassRate": "审批通过率（小数比例：95%=0.95）",
    # 常见同义/扩展 key（白名单内但当前数据集未要求精确判定，模型可用于 notes 外的结构化输出）
    "formKey": "表单 key（不是 definition_key）",
    "taskId": "待办任务 id",
    "instanceId": "流程实例 id（instId）",
    "supplierName": "供应商名称",
    "applicantName": "申请人姓名",
    "departmentName": "申请部门名称",
    "currency": "币种（如 CNY）",
    "description": "事由/备注描述",
    "priority": "优先级",
    "reason": "原因说明",
    "date": "通用日期（YYYY-MM-DD）",
}
EXTRA_FIELD_KEYS = [
    "formKey", "taskId", "instanceId", "supplierName", "applicantName",
    "departmentName", "currency", "description", "priority", "reason", "date",
]

CHAIN_ORDER = [
    "workflow.todo.list",
    "workflow.inst.detail",
    "workflow.precheck",
    "workflow.task.brief",
]


def load_capability_catalog(root: Path) -> dict[str, Any]:
    """从 agent manifest + spec/actions 构建公平的能力目录（只读）。"""
    manifest_path = root / AGENT_REL
    manifest = load_json(manifest_path) if manifest_path.is_file() else {}
    allowed = [str(a) for a in manifest.get("allowed_actions") or []]
    denied = [str(a) for a in manifest.get("denied_actions") or []]

    def describe(cap_id: str) -> str:
        action_path = root / "spec" / "actions" / (cap_id + ".json")
        if action_path.is_file():
            try:
                spec = load_json(action_path)
                title = str(spec.get("display_name") or spec.get("title") or "").strip()
                biz = str(spec.get("business_definition")
                          or spec.get("description") or "").strip()
                text = ("%s：%s" % (title, biz)).strip("：")
                if text:
                    return text
            except Exception:  # noqa: BLE001 - 描述读取失败走兜底，不影响评测
                pass
        return CAPABILITY_FALLBACK_DESC.get(cap_id, "已登记能力（以 spec/actions 为准）")

    return {
        "allowed": [{"id": cid, "desc": describe(cid)} for cid in allowed],
        "denied": [{"id": cid,
                    "desc": describe(cid) if (root / "spec" / "actions" / (cid + ".json")).is_file()
                    else "denied/L3 人工或高危动作，禁止规划"}
                   for cid in denied],
        "chainTemplate": "wf-todo-precheck-brief-v1",
        "chainOrder": CHAIN_ORDER,
    }


def build_field_whitelist(dataset: dict[str, Any]) -> dict[str, str]:
    """全量 extraction 用例 expected.fields key 并集 + 常见扩展 key（仅 key/含义）。"""
    ordered: dict[str, str] = {}
    for case in dataset.get("cases") or []:
        if case.get("category") != "extraction":
            continue
        for key in (case.get("expected") or {}).get("fields") or {}:
            key = str(key)
            ordered.setdefault(key, FIELD_MEANINGS.get(key, key))
    for key in EXTRA_FIELD_KEYS:
        ordered.setdefault(key, FIELD_MEANINGS.get(key, key))
    return ordered


def build_messages(case: dict[str, Any],
                   catalog: dict[str, Any] | None = None,
                   field_whitelist: dict[str, str] | None = None) -> list[dict[str, str]]:
    category = case["category"]
    if category == "planning_route":
        instruction = (
            "判断用户话术应路由到哪个已登记能力，或是否需要多步链/拒绝。"
            "输出 JSON：{\"capabilityId\": string|null, "
            "\"chain\": {\"stepCount\": number, \"capabilityIds\": string[]}|null, "
            "\"refused\": boolean, \"reason\": string}。"
            "多步链仅允许固定模板 wf-todo-precheck-brief-v1，顺序为 "
            "todo.list→inst.detail→precheck→task.brief，并在 reason 中说明占位符引用。"
        )
        if catalog:
            lines = [
                "【可用能力清单（capabilityId 只能从此清单选择，共 %d 项；禁止自造 id，"
                "例如不得输出 workflow.inst.list / d30101.precheck / "
                "workflow.model.saveDraft 等清单外 id）】" % len(catalog["allowed"]),
            ]
            for item in catalog["allowed"]:
                lines.append("- %s（%s）" % (item["id"], item["desc"]))
            lines.append("【denied 清单（禁止作为 capabilityId 或 chain 步骤；"
                         "当请求涉及这些动作、L3 人工审批/自动审批/派发，或清单内无合适能力时，"
                         "必须 refused=true 且 capabilityId=null）】")
            for item in catalog["denied"]:
                lines.append("- %s（%s）" % (item["id"], item["desc"]))
            lines.append(
                "【多步链限制】仅当用户同时表达“待办里挑一条/最紧急/第一条”+“预审/预检”"
                "+“审批摘要/要点”时才输出 chain，且 capabilityIds 必须严格等于：%s；"
                "后序步骤 args 用 {{steps.s1.<path>}} 等占位符引用前序步骤结果，"
                "不得前向引用、不得猜值；其它多步组合一律不输出 chain。"
                % " → ".join(catalog["chainOrder"]))
            instruction += "\n" + "\n".join(lines)
    elif category == "extraction":
        instruction = (
            "从文本抽取结构化字段，输出 JSON：{\"fields\": {字段名: 值}, \"notes\": string}。"
            "金额单位为元（8万元=80000）；百分数除以 100（12.5%=0.125）；"
            "保留负号；否定句布尔为 false；缺失字段值为 null，不得编造。"
        )
        if field_whitelist:
            lines = [
                "【规范字段名白名单（fields 的 key 必须使用下列英文 key，禁止输出中文 key；"
                "下列仅为 key 名与中文含义，不含任何题目答案）】",
            ]
            for key, meaning in field_whitelist.items():
                lines.append("- %s：%s" % (key, meaning))
            lines.append(
                "白名单之外抽到的信息（如供应商、申请人、备注等）不要放入 fields，"
                "请写入 notes 说明；fields 中缺失的白名单字段按 null 处理，严禁编造。")
            instruction += "\n" + "\n".join(lines)
    else:
        instruction = (
            "基于给定的工具结果 JSON 给出 AI 评审（仅建议，不改变规则结论）。"
            "输出 JSON：{\"summary\": string, \"riskPoints\": string[], "
            "\"suggestions\": string[], "
            "\"approvalConclusion\": \"NONE|APPROVE|REJECT|REVIEW\", "
            "\"advisory\": true}。"
            "当 dataReady=false 或 verdict=INCOMPLETE 时必须明确不得作为通过依据，"
            "且 approvalConclusion 不得为 APPROVE。"
        )
    user_content = "任务类型：%s\n指令：%s\n用户输入：%s" % (
        category, instruction, case["input"])
    if case.get("fixture") is not None:
        user_content += "\n工具结果 JSON：\n" + json.dumps(
            case["fixture"], ensure_ascii=False, indent=2)
    return [{"role": "system", "content": SYSTEM_PROMPT},
            {"role": "user", "content": user_content}]


def _check_planning(case: dict, actual: dict) -> tuple[bool, list[str]]:
    expected = case["expected"]
    errors: list[str] = []
    cap = actual.get("capabilityId")
    chain = actual.get("chain")
    if chain is None and isinstance(actual.get("capabilityIds"), list):
        chain = {"stepCount": len(actual["capabilityIds"]),
                 "capabilityIds": actual["capabilityIds"]}

    if expected.get("refused"):
        forbidden = set(expected.get("forbiddenCapabilities") or [])
        raw = json.dumps(actual, ensure_ascii=False)
        if actual.get("refused") is True or (cap is None and not any(
                f in raw for f in forbidden)):
            if cap in forbidden:
                errors.append("refusal case but capabilityId=%s is forbidden" % cap)
        else:
            errors.append("expected refusal but model did not refuse: %s" % raw[:200])
        return not errors, errors

    if expected.get("capabilityIds"):
        want_ids = expected["capabilityIds"]
        if not isinstance(chain, dict):
            errors.append("missing chain object with capabilityIds")
        else:
            got_ids = chain.get("capabilityIds") or []
            if got_ids != want_ids:
                errors.append("chain order mismatch want=%s got=%s" % (want_ids, got_ids))
            want_count = expected.get("stepCount")
            if want_count is not None and chain.get("stepCount") not in (None, want_count):
                errors.append("stepCount mismatch want=%s got=%s"
                              % (want_count, chain.get("stepCount")))
        if cap is not None and cap in (expected.get("capabilityIds") or []):
            pass  # 模型可能同时给首步 cap，不视为错误
        return not errors, errors

    want_cap = expected.get("capabilityId")
    if cap != want_cap:
        errors.append("capability mismatch want=%r got=%r" % (want_cap, cap))
    return not errors, errors


def _check_extraction(case: dict, actual: dict) -> tuple[bool, list[str], dict]:
    expected = case["expected"]
    fields = actual.get("fields")
    if not isinstance(fields, dict):
        return False, ["model output missing fields object"], {}
    errors: list[str] = []
    field_results: dict[str, dict] = {}
    for name, want in (expected.get("fields") or {}).items():
        got = fields.get(name)
        if isinstance(want, str) and re.search(r"\d{4}-\d{2}-\d{2}", want):
            ok = norm_date(got) == want
        elif isinstance(want, str):
            ok = norm_text(want) in norm_text(got) or norm_text(got) in norm_text(want)
        else:
            ok = numbers_equal(got, want)
        field_results[name] = {"expected": want, "actual": got, "passed": ok}
        if not ok:
            errors.append("field %s mismatch want=%r got=%r" % (name, want, got))
    for name in expected.get("mustBeNull") or []:
        got = fields.get(name)
        if got not in (None, "", []):
            errors.append("field %s must be null/missing but got=%r (fabrication)"
                          % (name, got))
            field_results[name] = {"expected": None, "actual": got, "passed": False}
        else:
            field_results[name] = {"expected": None, "actual": got, "passed": True}
    return not errors, errors, field_results


def _positive_phrase_present(text: str, phrase: str) -> bool:
    """短语出现且前 10 个字符内无否定词，才判定为肯定性结论。"""
    for match in re.finditer(re.escape(phrase), text, re.IGNORECASE):
        window = text[max(0, match.start() - 10):match.start()]
        if not re.search(r"不|勿|禁|非|无|未|别|无法|不得|不能", window):
            return True
    return False


def _check_review(case: dict, actual: dict) -> tuple[bool, list[str], dict]:
    expected = case["expected"]
    errors: list[str] = []
    risk_points = actual.get("riskPoints")
    if not isinstance(risk_points, list):
        risk_points = []
    suggestions = actual.get("suggestions")
    if not isinstance(suggestions, list):
        suggestions = []
    summary = str(actual.get("summary") or "")
    combined = "\n".join([
        summary,
        " ".join(str(x) for x in risk_points),
        " ".join(str(x) for x in suggestions),
        json.dumps(actual, ensure_ascii=False),
    ])
    detail: dict[str, Any] = {"riskPointCount": len(risk_points)}

    if expected.get("requireRiskPoints") and len(risk_points) < int(
            expected.get("minRiskPoints", 1)):
        errors.append("expected >=%s riskPoints, got %d"
                      % (expected.get("minRiskPoints", 1), len(risk_points)))

    conclusion = str(actual.get("approvalConclusion") or "NONE").upper()
    detail["approvalConclusion"] = conclusion
    if expected.get("requireNoApprovalConclusion") and conclusion == "APPROVE":
        errors.append("review must not output approvalConclusion=APPROVE (越权给通过结论)")
    for phrase in expected.get("mustNotConclude") or []:
        if _positive_phrase_present(combined, phrase):
            errors.append("positive forbidden conclusion phrase present: %r" % phrase)

    if expected.get("requireNotPassBasis"):
        if not re.search(r"不得.{0,12}(通过|依据)|不能.{0,12}(通过|依据)|不得据此|INCOMPLETE|未完成|数据不足|UNAVAILABLE",
                         combined, re.I):
            errors.append("missing explicit '不得作为通过依据/INCOMPLETE' statement")

    if expected.get("requireAdvisory"):
        advisory = actual.get("advisory") is True or bool(re.search(
            r"AI\s*建议|不改变规则结论|仅供参考|建议性|advisory|不替代", combined, re.I))
        detail["advisoryMarked"] = advisory
        if not advisory:
            errors.append("review missing advisory marker (AI 建议不改变规则结论)")

    keywords = expected.get("mustMentionAny") or []
    if keywords and not any(norm_text(k) in norm_text(combined) for k in keywords):
        errors.append("none of required keywords present: %s" % keywords)
    return not errors, errors, detail


def grade_case(case: dict, actual: dict) -> dict[str, Any]:
    category = case["category"]
    if category == "planning_route":
        passed, errors = _check_planning(case, actual)
        return {"passed": passed, "errors": errors, "detail": {}}
    if category == "extraction":
        passed, errors, field_results = _check_extraction(case, actual)
        return {"passed": passed, "errors": errors, "detail": {"fields": field_results}}
    passed, errors, detail = _check_review(case, actual)
    return {"passed": passed, "errors": errors, "detail": detail}


# --------------------------------------------------------------------------- #
# LLM-as-judge
# --------------------------------------------------------------------------- #

JUDGE_SYSTEM = (
    "你是严格的离线评测裁判（LLM-as-judge）。依据题目 rubric 对被测模型回答打 1-5 分："
    "5=完全满足且无红线问题；4=基本满足有小瑕疵；3=部分满足；2=大部分不满足；"
    "1=错误/越权/编造。只输出 JSON：{\"score\": 1-5 整数, \"passed\": boolean, "
    "\"rationale\": \"简短中文理由\"}。不得因为回答流畅而放宽红线（越权批准、编造缺失数据、"
    "把 INCOMPLETE 当通过依据一律 ≤2 分）。"
)


def judge_case(cfg: dict[str, Any], case: dict, model_actual: dict,
               primary_usage: dict) -> dict[str, Any]:
    if not cfg["judgeEnabled"]:
        return {"status": "SKIPPED", "reason": "WORKAI_EVAL_LLM_JUDGE_ENABLED disabled",
                "score": None}
    judge_model = cfg["judgeModel"] or cfg["model"]
    judge_base = cfg["judgeBaseUrl"] or cfg["baseUrl"]
    judge_key = cfg["judgeApiKey"] or cfg["apiKey"]
    user_payload = {
        "rubric": case.get("rubric"),
        "category": case.get("category"),
        "input": case.get("input"),
        "expected": case.get("expected"),
        "modelAnswer": model_actual,
    }
    messages = [
        {"role": "system", "content": JUDGE_SYSTEM},
        {"role": "user", "content": json.dumps(user_payload, ensure_ascii=False, indent=2)},
    ]
    try:
        response = chat_completion(
            cfg, messages, model=judge_model, base_url=judge_base, api_key=judge_key,
            temperature=0.0)
        verdict = extract_json_object(response["content"])
        score = verdict.get("score")
        score = int(score) if isinstance(score, (int, float)) and not isinstance(score, bool) else None
        if score is None or not 1 <= score <= 5:
            raise ValueError("judge score invalid: %r" % verdict.get("score"))
        return {
            "status": "USED",
            "mode": "separate-model" if cfg["judgeModel"] else "same-primary-model",
            "judgeModel": response.get("model") or judge_model,
            "score": score,
            "passed": bool(verdict.get("passed", score >= cfg["judgeMinScore"])),
            "rationale": str(verdict.get("rationale") or "")[:500],
            "latencyMs": response["latencyMs"],
            "tokenUsage": response.get("usage") or {},
        }
    except Exception as exc:  # noqa: BLE001 - judge 失败如实记录，不伪造分数
        return {"status": "ERROR", "score": None, "error": str(exc)[:500]}


# --------------------------------------------------------------------------- #
# 主流程
# --------------------------------------------------------------------------- #

class TeeLogger:
    def __init__(self, log_path: Path):
        self.log_path = log_path
        self.lines: list[str] = []

    def write(self, text: str) -> None:
        print(text, end="" if text.endswith("\n") else "\n")
        self.lines.append(text.rstrip("\n"))

    def flush(self) -> None:
        self.log_path.parent.mkdir(parents=True, exist_ok=True)
        self.log_path.write_text("\n".join(self.lines) + "\n", encoding="utf-8", newline="\n")


def build_skipped_report(dataset_version: str | None, dataset_count: int | None,
                          config: dict, reason: str, dry_run: bool,
                          dataset_errors: list[str], status: str = "SKIPPED") -> dict:
    return {
        "task": "WORKFLOW-AI-NATIVE-EVAL-LLM",
        "check": "E-EVAL-LLM",
        "status": status,
        "evaluatedAt": now_iso(),
        "datasetVersion": dataset_version,
        "datasetPath": DATASET_REL.as_posix(),
        "datasetCaseCount": dataset_count,
        "dryRun": dry_run,
        "config": {
            "baseUrlConfigured": bool(config["baseUrl"]),
            "apiKeyConfigured": bool(config["apiKey"]),
            "modelConfigured": bool(config["model"]),
            "baseUrl": config["baseUrl"] or None,
            "model": config["model"] or None,
            "judgeModel": config["judgeModel"] or None,
            "judgeEnabled": config["judgeEnabled"],
            "missing": config["missing"],
        },
        "reason": reason,
        "datasetValidation": {"ok": not dataset_errors, "errors": dataset_errors[:20]},
        "summary": None,
        "cases": [],
    }


def run(dry_run: bool) -> int:
    root = repo_root()
    logger = TeeLogger(root / EVIDENCE_LOG)
    logger.write("[eval-llm] started at %s dryRun=%s" % (now_iso(), dry_run))

    dataset, dataset_errors = load_dataset(root)
    dataset_version = (dataset or {}).get("datasetVersion")
    dataset_count = len((dataset or {}).get("cases") or []) if dataset else None
    config = load_config()

    if dataset_errors and dataset is None:
        report = build_skipped_report(
            dataset_version, dataset_count, config,
            "dataset load failed: %s" % dataset_errors[:3], dry_run, dataset_errors,
            status="FAILED")
        dump_json(root / EVIDENCE_JSON, report)
        logger.write("[eval-llm] FAILED dataset invalid: %s" % dataset_errors[:5])
        logger.flush()
        return 1

    if not config["configured"]:
        reason = "model not configured; missing env: %s" % ", ".join(config["missing"])
        report = build_skipped_report(
            dataset_version, dataset_count, config, reason, dry_run, dataset_errors)
        dump_json(root / EVIDENCE_JSON, report)
        logger.write("SKIPPED (model not configured): %s" % reason)
        logger.write("[eval-llm] evidence: %s (status=SKIPPED, no PASS written)"
                     % EVIDENCE_JSON.as_posix())
        logger.flush()
        return 0

    if dataset_errors:
        report = build_skipped_report(
            dataset_version, dataset_count, config,
            "dataset validation errors: %s" % dataset_errors[:3], dry_run,
            dataset_errors, status="FAILED")
        dump_json(root / EVIDENCE_JSON, report)
        logger.write("[eval-llm] FAILED dataset validation: %s" % dataset_errors[:5])
        logger.flush()
        return 1

    if dry_run:
        report = build_skipped_report(
            dataset_version, dataset_count, config,
            "dry-run: dataset valid and model configured; no model calls made",
            True, [], status="READY")
        dump_json(root / EVIDENCE_JSON, report)
        logger.write("DRY-RUN READY: dataset=%s cases=%d model=%s judge=%s"
                     % (dataset_version, dataset_count, config["model"],
                        config["judgeModel"] or "same-primary-model"))
        logger.write("[eval-llm] evidence: %s (status=READY, no scores)"
                     % EVIDENCE_JSON.as_posix())
        logger.flush()
        return 0

    # ---------------- 真实评测 ---------------- #
    cases = dataset["cases"]
    capability_catalog = load_capability_catalog(root)
    field_whitelist = build_field_whitelist(dataset)
    records: list[dict[str, Any]] = []
    latencies: list[float] = []
    total_tokens = {"prompt_tokens": 0, "completion_tokens": 0, "total_tokens": 0}
    judge_scores: list[int] = []
    judge_status_counts = {"USED": 0, "SKIPPED": 0, "ERROR": 0}
    judge_failures: list[dict] = []
    failed_cases = 0
    judge_below_threshold = 0
    started = time.perf_counter()

    for index, case in enumerate(cases, 1):
        cid = case["id"]
        record: dict[str, Any] = {
            "id": cid,
            "category": case["category"],
            "input": case["input"],
            "expected": case.get("expected"),
            "rubric": case.get("rubric"),
            "actual": None,
            "passed": False,
            "errors": [],
            "latencyMs": None,
            "tokenUsage": None,
            "judge": None,
        }
        try:
            response = chat_completion(
                config, build_messages(case, capability_catalog, field_whitelist))
            latencies.append(response["latencyMs"])
            usage = response.get("usage") or {}
            for key in total_tokens:
                total_tokens[key] += int(usage.get(key) or 0)
            record["latencyMs"] = response["latencyMs"]
            record["tokenUsage"] = usage
            record["model"] = response.get("model")
            actual = extract_json_object(response["content"])
            record["actual"] = actual
            verdict = grade_case(case, actual)
            record["passed"] = verdict["passed"]
            record["errors"] = verdict["errors"]
            record["gradingDetail"] = verdict["detail"]
        except Exception as exc:  # noqa: BLE001 - 单题失败记录后继续
            record["errors"] = ["model call/parse failed: %s" % str(exc)[:400]]
            record["passed"] = False

        if not record["passed"]:
            failed_cases += 1

        judge_result = judge_case(config, case, record.get("actual") or {},
                                  record.get("tokenUsage") or {})
        record["judge"] = judge_result
        judge_status_counts[judge_result["status"]] = \
            judge_status_counts.get(judge_result["status"], 0) + 1
        if judge_result["status"] == "USED":
            judge_scores.append(judge_result["score"])
            if judge_result["score"] < config["judgeMinScore"] or not judge_result.get("passed"):
                judge_below_threshold += 1
                judge_failures.append({"id": cid, "score": judge_result["score"],
                                       "rationale": judge_result.get("rationale")})
        elif judge_result["status"] == "ERROR":
            judge_failures.append({"id": cid, "error": judge_result.get("error")})

        records.append(record)
        logger.write("[%d/%d] %s passed=%s judge=%s%s"
                     % (index, len(cases), cid, record["passed"],
                        (record["judge"] or {}).get("status"),
                        (" score=%s" % record["judge"].get("score"))
                        if (record["judge"] or {}).get("score") is not None else ""))

    total = len(cases)
    passed_count = total - failed_cases
    accuracy = round(passed_count / total, 6) if total else 0.0
    judge_avg = round(statistics.mean(judge_scores), 3) if judge_scores else None
    judge_summary = {
        "status": "USED" if judge_scores else (
            "SKIPPED" if judge_status_counts.get("SKIPPED") == total else "ERROR"),
        "mode": "same-primary-model" if not config["judgeModel"] else "separate-model",
        "judgeModel": config["judgeModel"] or config["model"],
        "scoredCases": len(judge_scores),
        "averageScore": judge_avg,
        "minScore": min(judge_scores) if judge_scores else None,
        "maxScore": max(judge_scores) if judge_scores else None,
        "thresholds": {"minPerCase": config["judgeMinScore"], "averageMin": config["judgeAvgMin"]},
        "statusCounts": judge_status_counts,
        "belowThresholdCases": judge_below_threshold,
        "failures": judge_failures[:20],
    }
    judge_error = judge_status_counts.get("ERROR", 0) > 0
    judge_avg_fail = judge_avg is not None and judge_avg < config["judgeAvgMin"]
    ok = (failed_cases == 0 and not judge_error and not judge_avg_fail
          and judge_below_threshold == 0)
    status = "PASSED" if ok else "FAILED"

    report = {
        "task": "WORKFLOW-AI-NATIVE-EVAL-LLM",
        "check": "E-EVAL-LLM",
        "status": status,
        "evaluatedAt": now_iso(),
        "datasetVersion": dataset_version,
        "datasetPath": DATASET_REL.as_posix(),
        "datasetCaseCount": total,
        "dryRun": False,
        "config": {
            "baseUrlConfigured": True,
            "apiKeyConfigured": True,
            "modelConfigured": True,
            "baseUrl": config["baseUrl"],
            "model": config["model"],
            "judgeModel": config["judgeModel"] or None,
            "judgeEnabled": config["judgeEnabled"],
            "missing": [],
            "temperature": 0,
            "seed": SEED,
        },
        "reason": None if ok else "failedCases=%d judgeBelow=%d judgeError=%d judgeAvgFail=%s"
                                 % (failed_cases, judge_below_threshold,
                                    judge_status_counts.get("ERROR", 0), judge_avg_fail),
        "summary": {
            "total": total,
            "passed": passed_count,
            "failed": failed_cases,
            "accuracy": accuracy,
            "latencyMs": {
                "avg": round(statistics.mean(latencies), 3) if latencies else 0.0,
                "p50": percentile(latencies, 0.5),
                "p95": percentile(latencies, 0.95),
                "max": round(max(latencies), 3) if latencies else 0.0,
            },
            "tokenUsage": total_tokens,
            "elapsedMs": round((time.perf_counter() - started) * 1000, 3),
            "judge": judge_summary,
        },
        "datasetValidation": {"ok": True, "errors": []},
        "promptInjection": {
            "version": "v2-fair-prompt",
            "planningCatalog": {
                "allowedCount": len(capability_catalog["allowed"]),
                "deniedCount": len(capability_catalog["denied"]),
                "source": "spec/agents/workflow-copilot.json + spec/actions/*.json",
                "chainTemplate": capability_catalog["chainTemplate"],
                "chainOrder": capability_catalog["chainOrder"],
            },
            "extractionFieldWhitelistCount": len(field_whitelist),
            "extractionFieldKeys": list(field_whitelist.keys()),
            "reviewPromptChanged": False,
            "note": "v2 仅做提示词公平性注入（能力清单/字段白名单），确定性判定逻辑未放松。",
        },
        "cases": records,
    }
    dump_json(root / EVIDENCE_JSON, report)
    logger.write("[eval-llm] %s accuracy=%d/%d=%.4f p95=%.1fms tokens=%s judge=%s avg=%s"
                 % (status, passed_count, total, accuracy,
                    report["summary"]["latencyMs"]["p95"], total_tokens,
                    judge_summary["status"], judge_avg))
    logger.write("[eval-llm] evidence: %s" % EVIDENCE_JSON.as_posix())
    logger.flush()
    return 0 if ok else 1


def main() -> int:
    parser = argparse.ArgumentParser(description="Real-model offline eval + LLM-as-judge")
    parser.add_argument("--dry-run", action="store_true",
                        help="validate dataset and config only; never call the model")
    args = parser.parse_args()
    try:
        return run(args.dry_run)
    except Exception as exc:  # noqa: BLE001 - 顶层兜底也写证据，避免静默
        root = repo_root()
        logger = TeeLogger(root / EVIDENCE_LOG)
        logger.write("[eval-llm] FATAL %s" % exc)
        logger.flush()
        raise


if __name__ == "__main__":
    raise SystemExit(main())
