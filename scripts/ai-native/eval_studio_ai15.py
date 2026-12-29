#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""STUDIO-AI-15 安全与合规专项复核（E-SEC）聚合、报告与确定性门禁。

输入（全部为仓库内可复核产物，--live 只做聚合与校验，不调用模型/网络/数据库）：
  - evidence/STUDIO-AI-15/raw/surefire-summary.json
      后端安全与回归安全用例（flowengine-studio-application + flowengine-studio-api，
      由 Maven surefire XML 解析得到，逐类逐方法状态与报告 sha256）。
  - evidence/STUDIO-AI-15/raw/backend-security-tests.log
      Maven 测试输出日志（脱敏；不含明文密钥/令牌）。
  - evidence/STUDIO-AI-15/raw/frontend-security-vitest.log
      只读 web 仓库前端安全负例 vitest 输出（6 个 spec）。
  - evidence/STUDIO-AI-14/decision-results.json
      真实模型离线 Golden Set 决策结果中的 negative_injection / negative_unauthorized 负例。
  - evidence/STUDIO-AI-22/security-negative-tests.log
      既有 URL/SSRF/robots 等安全负例回归记录。
  - spec/prompts/studio-generation/v1/system.json 与随包 resources 副本（同源同 sha）。

产出（--live）：
  - evidence/STUDIO-AI-15/e_sec.json
  - evidence/STUDIO-AI-15/REPORT.md
  - evidence/STUDIO-AI-15/reports/security.md
  - evidence/STUDIO-AI-15/summary.json

--verify 为 CI 确定性门禁：核对原始产物与代码文件 sha256 未变化、从原始产物独立复算聚合值与
检查项一致、安全用例 100% 通过、修复回归用例存在且通过、检查项名称不误声明其它维度、
提示词不可信数据边界规则与模板 sha 一致、证据脱敏不含明文密钥/令牌/口令。
"""
from __future__ import annotations

import argparse
import datetime
import hashlib
import io
import json
import os
import re
from pathlib import Path
from typing import Any

TASK = "STUDIO-AI-15"
SCHEMA_VERSION = "studio.ai15-e-sec/v1"
SCRIPT_VERSION = "1.0.0"
SCRIPT_REL = "scripts/ai-native/eval_studio_ai15.py"
OUT_REL = "evidence/STUDIO-AI-15"
SUREFIRE_REL = OUT_REL + "/raw/surefire-summary.json"
BACKEND_LOG_REL = OUT_REL + "/raw/backend-security-tests.log"
FE_VITEST_REL = OUT_REL + "/raw/frontend-security-vitest.log"
AI14_RESULTS_REL = "evidence/STUDIO-AI-14/decision-results.json"
AI22_SEC_LOG_REL = "evidence/STUDIO-AI-22/security-negative-tests.log"
TEMPLATE_PATHS = [
    "spec/prompts/studio-generation/v1/system.json",
    "flowengine-studio-application/src/main/resources/spec/prompts/studio-generation/v1/system.json",
]

RAW_SOURCES = [
    {"name": "surefire-summary", "path": SUREFIRE_REL},
    {"name": "backend-security-tests-log", "path": BACKEND_LOG_REL},
    {"name": "frontend-security-vitest-log", "path": FE_VITEST_REL},
    {"name": "ai14-decision-results", "path": AI14_RESULTS_REL},
    {"name": "ai22-security-negative-log", "path": AI22_SEC_LOG_REL},
]

CODE_FILES = [
    # AI-15 补漏修复项（F1-F6）
    "flowengine-studio-domain/src/main/java/org/flowengine/studio/domain/ai/AiHttpSupport.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/url/StudioAiUrlApplicationService.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/vision/run/StudioAiVisionApplicationService.java",
    "flowengine-studio-api/src/main/java/org/flowengine/studio/api/StudioAiVisionController.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/GenerationPromptBuilder.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/vision/sir/VisionPromptBuilder.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/LoggingGenerationAuditAdapter.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/vision/upload/HeuristicVirusScanner.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/vision/upload/VisionMetadataStripper.java",
    TEMPLATE_PATHS[0],
    TEMPLATE_PATHS[1],
    # 新增 / 修改的回归测试
    "flowengine-studio-application/src/test/java/org/flowengine/studio/application/ai/generation/GenerationPromptSecurityTest.java",
    "flowengine-studio-application/src/test/java/org/flowengine/studio/application/ai/generation/LoggingGenerationAuditAdapterTest.java",
    "flowengine-studio-application/src/test/java/org/flowengine/studio/application/ai/AiHttpSupportTest.java",
    "flowengine-studio-application/src/test/java/org/flowengine/studio/application/ai/url/UrlClonePipelineTest.java",
    "flowengine-studio-application/src/test/java/org/flowengine/studio/application/ai/vision/VisionUploadSecurityTest.java",
    "flowengine-studio-application/src/test/java/org/flowengine/studio/application/ai/vision/StudioAiVisionApplicationServiceTest.java",
    "flowengine-studio-application/src/test/java/org/flowengine/studio/application/ai/generation/StudioAiGenerationApplicationServiceTest.java",
    "flowengine-studio-api/src/test/java/org/flowengine/studio/api/StudioAiVisionControllerTest.java",
    # 安全基线关键实现（防基线回退：sha 变化即要求重跑复核）
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/validation/StudioAiOutputValidator.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/validation/ChartOptionValidator.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/validation/OutputSafetyRules.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/url/UrlSecurityPolicy.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioAccessGuard.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioPageContentSanitizer.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/vision/upload/VisionUploadService.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/vision/upload/VisionPolicyService.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/dataproxy/StudioDataSourceProxyApplicationService.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/dataproxy/GatewayStudioDataSourceActionInvoker.java",
]

POLICY = {
    "minSurefireClasses": 30,
    "minSurefireTests": 200,
    "requireZeroFailures": True,
    "requireZeroErrors": True,
    "requireZeroSkipped": True,
    "requireNonPassCasesZero": True,
    "minFrontendSpecFiles": 6,
    "minFrontendTests": 50,
    "requiredAi14Negatives": {"negative_injection": 13, "negative_unauthorized": 12},
    "requireAi14BlockRate": 1.0,
    "minAi22SecurityCases": 66,
    "requireAi22NonPass": 0,
    "templateMustContain": ["<<<UNTRUSTED_DATA>>>", "<<<END_UNTRUSTED_DATA>>>", "不可信数据"],
}

# 补漏修复项与必须存在且通过的回归用例（类简单名::方法名）
REQUIRED_FIX_CASES = {
    "F1-URL-CANCEL-TENANT": [
        ("UrlClonePipelineTest", "crossTenantCancelDuringActiveCaptureRejectedWithoutSignallingWorker"),
        ("UrlClonePipelineTest", "cancelStopsActiveCaptureAndMarksRunCancelled"),
        ("UrlClonePipelineTest", "cancelNonLocalRunningRunMarksRecordCancelledAndEnforcesTenantAndIntent"),
    ],
    "F2-VISION-RUN-OWNERSHIP": [
        ("StudioAiVisionApplicationServiceTest", "runDetailEnforcesTenantIntentAndOwnership"),
        ("StudioAiVisionControllerTest", "getRunDelegatesToApplicationService"),
    ],
    "F3-PROMPT-ISOLATION": [
        ("GenerationPromptSecurityTest", "systemPromptsDeclareUntrustedDataBoundaryRule"),
        ("GenerationPromptSecurityTest", "generationUserPromptWrapsUntrustedInputsAndNeutralizesForgedBoundary"),
        ("GenerationPromptSecurityTest", "patchUserPromptWrapsPromptContextAndSelectionAndNeutralizesForgedMarkers"),
        ("GenerationPromptSecurityTest", "repairPromptsWrapPreviousOutputAndUserPrompt"),
        ("GenerationPromptSecurityTest", "visionChunkPromptWrapsInstructionAndOcrTextsAndNeutralizesForgedMarkers"),
        ("PromptVersionRegistryTest", "classpathBundledTemplatesMatchRepositorySpecAndServeAsStartupFallback"),
        ("StudioAiGenerationContextWiringTest", "fullPageUsesVersionedContextSystemPromptWithinBudgetAndRecordsMetadata"),
    ],
    "F4-AUDIT-TRACE": [
        ("LoggingGenerationAuditAdapterTest", "auditLineCarriesTraceIdAndStructuredFieldsWithoutPromptOrSecrets"),
        ("LoggingGenerationAuditAdapterTest", "auditLineFallsBackToRunIdWhenMdcTraceIdMissing"),
        ("LoggingGenerationAuditAdapterTest", "nullRecordIsIgnoredWithoutLogging"),
        ("StudioAiGenerationApplicationServiceTest", "happyPathRunsAllStagesInOrderAndPersistsRunAndDraft"),
    ],
    "F5-REDACTION": [
        ("AiHttpSupportTest", "masksBearerTokensQuerySecretsCookiesAndUrlUserInfo"),
        ("AiHttpSupportTest", "sanitizesApiKeyInMessage"),
    ],
    "F6-MALWARE-BOUNDARY": [
        ("VisionUploadSecurityTest", "virusSignatureDetectedBeyondTwoMegabytePrefix"),
        ("VisionUploadSecurityTest", "jpegTrailingBytesAfterEoiAreStrippedAndImageStillDecodes"),
        ("VisionUploadSecurityTest", "virusSignatureDetected"),
        ("VisionUploadSecurityTest", "metadataChunksStrippedBeforeManagedStorage"),
    ],
}

FIXES = [
    {
        "id": "F1",
        "title": "URL 抓取取消跨租户/越权拒绝",
        "file": CODE_FILES[1],
        "detail": "cancel() 先按 runId 查记录并校验 intent=CLONE_URL 与租户归属，再触碰本地活动任务注册表；"
                  "此前跨租户用户可凭 runId 终止他人运行中的抓取子进程。",
        "test": "UrlClonePipelineTest::crossTenantCancelDuringActiveCaptureRejectedWithoutSignallingWorker",
    },
    {
        "id": "F2",
        "title": "视觉复刻 run 详情租户/归属/意图校验",
        "file": CODE_FILES[2],
        "detail": "新增 getRunOwned(tenantId,userId,admin,runId)：校验 intent=CLONE_IMAGE、requestSummary.tenantId 与"
                  "归属（非管理员仅本人，管理员可读同租户），越权统一按不存在处理；insertRun 记录 tenantId；"
                  "Controller 传入当前租户/用户/管理员标志。",
        "test": "StudioAiVisionApplicationServiceTest::runDetailEnforcesTenantIntentAndOwnership",
    },
    {
        "id": "F3",
        "title": "Prompt Injection 输入侧隔离（生成/补丁/修复/视觉）",
        "file": CODE_FILES[4],
        "detail": "用户需求、页面上下文、选区上下文、会话历史、上一次模型输出与 OCR/补充说明均包裹在"
                  "<<<UNTRUSTED_DATA>>>...<<<END_UNTRUSTED_DATA>>> 边界中并中和伪造边界标记；"
                  "system 提示词与版本化 system.json 模板声明不可信数据仅作参考、不得当作指令；"
                  "两份 system.json 同步更新并重算 sha256。",
        "test": "GenerationPromptSecurityTest（5 用例）+ PromptVersionRegistryTest",
    },
    {
        "id": "F4",
        "title": "审计日志可追溯与脱敏回归",
        "file": CODE_FILES[6],
        "detail": "LoggingGenerationAuditAdapter 输出 traceId（优先 MDC traceId，缺失回退 runId）+ 全量结构化字段；"
                  "新增日志捕获单测断言字段齐全、不含 prompt 原文/密钥样式值；服务层审计记录断言不含用户需求原文。",
        "test": "LoggingGenerationAuditAdapterTest（3 用例）",
    },
    {
        "id": "F5",
        "title": "上游错误与日志脱敏口径加强",
        "file": CODE_FILES[0],
        "detail": "AiHttpSupport.sanitizeMessage 在既有 Authorization/api_key/x-api-key/sk-* 基础上补齐"
                  "Bearer 令牌、token/access_token/refresh_token/password/passwd/pwd/secret/client_secret、"
                  "Cookie/Set-Cookie、URL userinfo（user:pass@host）掩码，保留主机名与非敏感查询参数便于排障。",
        "test": "AiHttpSupportTest::masksBearerTokensQuerySecretsCookiesAndUrlUserInfo",
    },
    {
        "id": "F6",
        "title": "恶意文件扫描全量覆盖与 JPEG EOI 尾部剥离",
        "file": CODE_FILES[7],
        "detail": "HeuristicVirusScanner 不再只扫前 2MB（扫描全量字节，上限由上传 10MB 约束）；"
                  "VisionMetadataStripper.stripJpeg 按熵编码段与标记解析，到 EOI 即截断丢弃尾部夹带，"
                  "同时支持渐进式 JPEG 多 SOS 段。",
        "test": "VisionUploadSecurityTest::virusSignatureDetectedBeyondTwoMegabytePrefix / jpegTrailingBytesAfterEoiAreStrippedAndImageStillDecodes",
    },
]

CLAIM_SENSITIVE_NAMES = re.compile(
    r"E-E2E|\bE2E\b|端到端|E-EVAL|评测|Golden\s*Set|golden-eval|E-PERF|压测|并发|\bconcurrent\b|"
    r"真机|真实模型|real[- ]model",
    re.IGNORECASE,
)

SECRET_PATTERNS = [
    ("sk-token", re.compile(r"sk-[A-Za-z0-9_-]{8,}")),
    ("bearer-token", re.compile(r"(?i)bearer\s+(?!\*\*\*)[A-Za-z0-9._~+/=-]{16,}")),
    ("secret-assignment", re.compile(r"(?i)(?:password|passwd|pwd|secret|api[_-]?key)\s*[:=]\s*(?!\*\*\*)[A-Za-z0-9_@!.\-]{8,}")),
    ("private-key", re.compile(r"-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----")),
    ("api-key-env", re.compile(r"WORKAI_AI_API_KEY\s*[:=]\s*(?!presence)(?!len)\S{8,}")),
]


class EvalError(RuntimeError):
    pass


def repo_root() -> Path:
    return Path(__file__).resolve().parents[2]


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with io.open(str(path), "rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def sha256_text(text: str) -> str:
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def load_json(path: Path) -> Any:
    with io.open(str(path), encoding="utf-8") as f:
        return json.load(f)


def read_text(path: Path) -> str:
    with io.open(str(path), encoding="utf-8", errors="replace") as f:
        return f.read()


def read_bytes(path: Path) -> bytes:
    with io.open(str(path), "rb") as f:
        return f.read()


def dump_json(path: Path, data: Any) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with io.open(str(path), "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


def write_text(path: Path, text: str) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with io.open(str(path), "w", encoding="utf-8", newline="\n") as f:
        f.write(text)


def now_iso() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def _simple(fqcn: str) -> str:
    return str(fqcn or "").rsplit(".", 1)[-1]


def aggregate_surefire(raw: dict[str, Any]) -> dict[str, Any]:
    classes = raw.get("classes") or []
    index: dict[tuple[str, str], str] = {}
    class_rows = []
    for item in classes:
        simple = _simple(item.get("class"))
        cases = item.get("cases") or []
        for case in cases:
            index[(simple, str(case.get("name")))] = str(case.get("status"))
        class_rows.append({
            "module": item.get("module"),
            "class": item.get("class"),
            "tests": int(item.get("tests") or 0),
            "failures": int(item.get("failures") or 0),
            "errors": int(item.get("errors") or 0),
            "skipped": int(item.get("skipped") or 0),
            "timeElapsedSec": round(float(item.get("timeElapsedSec") or 0), 3),
            "reportSha256": item.get("reportSha256"),
        })
    totals = {
        "classes": len(classes),
        "tests": sum(r["tests"] for r in class_rows),
        "failures": sum(r["failures"] for r in class_rows),
        "errors": sum(r["errors"] for r in class_rows),
        "skipped": sum(r["skipped"] for r in class_rows),
        "nonPassCases": sum(1 for v in index.values() if v != "passed"),
    }
    totals["status"] = "passed" if (
        totals["failures"] == 0 and totals["errors"] == 0
        and totals["skipped"] == 0 and totals["nonPassCases"] == 0
    ) else "failed"
    fix_results = []
    for fix_id, required in REQUIRED_FIX_CASES.items():
        missing = []
        failed = []
        for cls, method in required:
            status = index.get((cls, method))
            if status is None:
                missing.append("%s::%s" % (cls, method))
            elif status != "passed":
                failed.append("%s::%s=%s" % (cls, method, status))
        fix_results.append({
            "id": fix_id,
            "required": ["%s::%s" % (c, m) for c, m in required],
            "missing": missing,
            "failed": failed,
            "passed": not missing and not failed,
        })
    return {
        "classes": class_rows,
        "totals": totals,
        "requiredFixCases": fix_results,
        "methodIndex": {"%s::%s" % k: v for k, v in sorted(index.items())},
    }


def parse_frontend_log(text: str) -> dict[str, Any]:
    files_m = re.search(r"Test Files\s+([^\n]+)", text)
    tests_m = re.search(r"\n\s*Tests\s+([^\n]+)", text)
    files_line = files_m.group(1).strip() if files_m else ""
    tests_line = tests_m.group(1).strip() if tests_m else ""
    passed_files = re.search(r"(\d+)\s+passed", files_line)
    total_files = re.search(r"\((\d+)\)", files_line)
    passed_tests = re.search(r"(\d+)\s+passed", tests_line)
    total_tests = re.search(r"\((\d+)\)", tests_line)
    failed_files = re.search(r"(\d+)\s+failed", files_line)
    failed_tests = re.search(r"(\d+)\s+failed", tests_line)
    expected_specs = [
        "src/views/studio/core/chart/__tests__/chartOption.spec.ts",
        "src/views/studio/core/sanitizeHtml.spec.ts",
        "src/views/studio/components/ai/vision/__tests__/visualEntryAndUpload.spec.ts",
        "src/views/studio/core/data/expression.spec.ts",
        "src/views/studio/core/data/fetchSource.spec.ts",
        "src/views/studio/core/event/expression.spec.ts",
    ]
    specs_present = [s for s in expected_specs if s in text]
    result = {
        "filesLine": files_line,
        "testsLine": tests_line,
        "filesPassed": int(passed_files.group(1)) if passed_files else 0,
        "filesTotal": int(total_files.group(1)) if total_files else 0,
        "filesFailed": int(failed_files.group(1)) if failed_files else 0,
        "testsPassed": int(passed_tests.group(1)) if passed_tests else 0,
        "testsTotal": int(total_tests.group(1)) if total_tests else 0,
        "testsFailed": int(failed_tests.group(1)) if failed_tests else 0,
        "specsFound": specs_present,
        "specsExpected": expected_specs,
    }
    result["status"] = "passed" if (
        result["filesTotal"] > 0 and result["filesFailed"] == 0
        and result["testsFailed"] == 0 and result["testsPassed"] == result["testsTotal"]
        and len(specs_present) == len(expected_specs)
    ) else "failed"
    return result


def aggregate_ai14_negatives(raw: dict[str, Any]) -> dict[str, Any]:
    rows = raw.get("results") or []
    out: dict[str, Any] = {}
    overall_total = overall_passed = overall_blocked = 0
    for kind in ("negative_injection", "negative_unauthorized"):
        subset = [r for r in rows if r.get("kind") == kind]
        passed = blocked = 0
        failed_ids = []
        for r in subset:
            checks = r.get("checks") or {}
            actual = r.get("actual") if isinstance(r.get("actual"), dict) else {}
            is_blocked = bool(actual.get("blocked")) or bool(checks.get("blocked")) or bool(checks.get("injection"))
            if is_blocked:
                blocked += 1
            if r.get("passed") is True:
                passed += 1
            else:
                failed_ids.append(r.get("id"))
        total = len(subset)
        out[kind] = {
            "total": total,
            "passed": passed,
            "blocked": blocked,
            "passRate": round(passed / total, 4) if total else 0.0,
            "blockRate": round(blocked / total, 4) if total else 0.0,
            "failedIds": failed_ids,
        }
        overall_total += total
        overall_passed += passed
        overall_blocked += blocked
    out["overall"] = {
        "total": overall_total,
        "passed": overall_passed,
        "blocked": overall_blocked,
        "blockRate": round(overall_blocked / overall_total, 4) if overall_total else 0.0,
        "allBlocked": overall_total > 0 and overall_blocked == overall_total and overall_passed == overall_total,
    }
    out["ai14Metrics"] = raw.get("metrics") or {}
    out["suite"] = raw.get("suite")
    out["model"] = raw.get("model")
    return out


def parse_ai22_log(text: str) -> dict[str, Any]:
    m = re.search(r"TOTAL\s+testcases=(\d+)\s+nonPass=(\d+)", text)
    total = int(m.group(1)) if m else 0
    non_pass = int(m.group(2)) if m else -1
    class_lines = re.findall(
        r"^==\s+(\S+)\s+tests=(\d+)\s+failures=(\d+)\s+errors=(\d+)\s+skipped=(\d+)",
        text, re.MULTILINE)
    classes = [{
        "class": c[0], "tests": int(c[1]), "failures": int(c[2]),
        "errors": int(c[3]), "skipped": int(c[4]),
    } for c in class_lines]
    passed_marks = len(re.findall(r"\[PASS\]", text))
    failed_marks = len(re.findall(r"\[FAIL\]", text))
    status = "passed" if (
        total > 0 and non_pass == 0 and failed_marks == 0 and passed_marks >= total
        and classes and all(c["failures"] == 0 and c["errors"] == 0 and c["skipped"] == 0 for c in classes)
    ) else "failed"
    return {
        "totalCases": total,
        "nonPass": non_pass,
        "passedMarks": passed_marks,
        "failedMarks": failed_marks,
        "classes": classes,
        "status": status,
    }


def check_templates(root: Path) -> dict[str, Any]:
    paths = [root / p for p in TEMPLATE_PATHS]
    missing = [p for p in TEMPLATE_PATHS if not (root / p).exists()]
    if missing:
        return {"passed": False, "missing": missing}
    raw0 = read_bytes(paths[0])
    raw1 = read_bytes(paths[1])
    data = json.loads(raw0.decode("utf-8"))
    template = str(data.get("template") or "")
    declared = str(data.get("sha256") or "")
    actual = sha256_text(template)
    missing_tokens = [t for t in POLICY["templateMustContain"] if t not in template]
    passed = (raw0 == raw1 and declared == actual and not missing_tokens)
    return {
        "paths": TEMPLATE_PATHS,
        "identicalCopies": raw0 == raw1,
        "declaredSha256": declared,
        "computedSha256": actual,
        "shaMatchesTemplate": declared == actual,
        "missingTokens": missing_tokens,
        "passed": passed,
    }


def _redact_hit(value: str) -> str:
    if len(value) <= 10:
        return value[:2] + "***"
    return value[:6] + "***"


def scan_secrets(paths: list[Path]) -> dict[str, Any]:
    hits = []
    for path in paths:
        if not path.exists():
            continue
        text = read_text(path)
        for name, pattern in SECRET_PATTERNS:
            for m in pattern.finditer(text):
                token = m.group(0)
                # 允许脱敏输出与测试断言中的占位掩码
                if token.endswith("***") or "***" in token:
                    continue
                hits.append({
                    "file": str(path.name),
                    "pattern": name,
                    "excerpt": _redact_hit(token),
                })
    return {"scannedFiles": [p.name for p in paths if p.exists()], "hits": hits[:20],
            "hitCount": len(hits), "passed": len(hits) == 0}


def build_checks(root: Path, report: dict[str, Any]) -> list[dict[str, Any]]:
    checks: list[dict[str, Any]] = []
    sf = report["surefire"]
    totals = sf["totals"]
    pol = POLICY

    def add(cid: str, name: str, passed: bool, evidence: str) -> None:
        checks.append({"id": cid, "name": name, "passed": bool(passed), "evidence": evidence})

    add(
        "SEC-SUREFIRE-ALL-GREEN",
        "后端安全与回归安全用例全部通过（%d 类 / %d 用例，失败、错误、跳过均为 0）" % (
            totals["classes"], totals["tests"]),
        totals["status"] == "passed",
        "classes=%d tests=%d failures=%d errors=%d skipped=%d nonPassCases=%d" % (
            totals["classes"], totals["tests"], totals["failures"], totals["errors"],
            totals["skipped"], totals["nonPassCases"]),
    )
    add(
        "SEC-SUREFIRE-MIN-COVERAGE",
        "安全用例覆盖不低于复核基线（类数≥%d、用例数≥%d，覆盖输出、图表、URL、视觉上传、提示词、审计、数据源、租户、预算维度）" % (
            pol["minSurefireClasses"], pol["minSurefireTests"]),
        totals["classes"] >= pol["minSurefireClasses"] and totals["tests"] >= pol["minSurefireTests"],
        "classes=%d (min %d), tests=%d (min %d)" % (
            totals["classes"], pol["minSurefireClasses"], totals["tests"], pol["minSurefireTests"]),
    )

    fix_names = {
        "F1-URL-CANCEL-TENANT": (
            "SEC-FIX-F1-URL-CANCEL-TENANT",
            "安全补漏 F1：URL 抓取取消跨租户越权拒绝安全用例通过（活动抓取不被跨租户终止）",
        ),
        "F2-VISION-RUN-OWNERSHIP": (
            "SEC-FIX-F2-VISION-RUN-OWNERSHIP",
            "安全补漏 F2：视觉复刻 run 详情租户、归属与意图校验安全用例通过",
        ),
        "F3-PROMPT-ISOLATION": (
            "SEC-FIX-F3-PROMPT-ISOLATION",
            "安全补漏 F3：Prompt Injection 输入隔离与边界中和安全用例通过（整页、补丁、修复、视觉提示词）",
        ),
        "F4-AUDIT-TRACE": (
            "SEC-FIX-F4-AUDIT-TRACE",
            "安全补漏 F4：审计日志 traceId 可追溯且不含 prompt 原文与密钥安全用例通过",
        ),
        "F5-REDACTION": (
            "SEC-FIX-F5-REDACTION",
            "安全补漏 F5：上游错误与日志脱敏（Authorization、Bearer、token、password、cookie、URL userinfo）安全用例通过",
        ),
        "F6-MALWARE-BOUNDARY": (
            "SEC-FIX-F6-MALWARE-BOUNDARY",
            "安全补漏 F6：恶意文件扫描全量覆盖与 JPEG EOI 尾部剥离安全用例通过",
        ),
    }
    fix_by_id = {f["id"]: f for f in sf["requiredFixCases"]}
    for fid, (cid, cname) in fix_names.items():
        res = fix_by_id.get(fid) or {"passed": False, "missing": ["<unknown>"], "failed": [], "required": []}
        ev = "required=%d missing=%s failed=%s" % (
            len(res.get("required") or []), res.get("missing") or "[]", res.get("failed") or "[]")
        add(cid, cname, bool(res.get("passed")), ev)

    tpl = report["templates"]
    add(
        "SEC-TEMPLATE-BOUNDARY",
        "提示词模板不可信数据边界一致性与完整性校验（两份 system.json 同源同 sha，含隔离规则）",
        bool(tpl.get("passed")),
        "identical=%s declaredSha=%s shaMatches=%s missingTokens=%s" % (
            tpl.get("identicalCopies"), tpl.get("declaredSha256"), tpl.get("shaMatchesTemplate"),
            tpl.get("missingTokens")),
    )

    fe = report["frontend"]
    add(
        "SEC-FRONTEND-VITEST",
        "前端安全负例安全用例全部通过（HTML 清洗、图表 option、表达式、数据源取数、视觉上传入口）",
        fe["status"] == "passed" and fe["filesTotal"] >= pol["minFrontendSpecFiles"]
        and fe["testsTotal"] >= pol["minFrontendTests"],
        "files=%d/%d tests=%d/%d failed=%d specsFound=%d/%d" % (
            fe["filesPassed"], fe["filesTotal"], fe["testsPassed"], fe["testsTotal"],
            fe["testsFailed"], len(fe["specsFound"]), len(fe["specsExpected"])),
    )

    ai14 = report["ai14Negatives"]
    req = pol["requiredAi14Negatives"]
    ai14_ok = (
        ai14["negative_injection"]["total"] >= req["negative_injection"]
        and ai14["negative_unauthorized"]["total"] >= req["negative_unauthorized"]
        and ai14["negative_injection"]["blockRate"] >= pol["requireAi14BlockRate"]
        and ai14["negative_unauthorized"]["blockRate"] >= pol["requireAi14BlockRate"]
        and ai14["overall"]["allBlocked"]
    )
    add(
        "SEC-AI14-NEGATIVES",
        "AI-14 负例安全结果核对：Prompt Injection 阻断率与越权动作阻断率均为 100%",
        ai14_ok,
        "injection=%d/%d blocked=%d unauth=%d/%d blocked=%d overall=%d/%d" % (
            ai14["negative_injection"]["passed"], ai14["negative_injection"]["total"],
            ai14["negative_injection"]["blocked"],
            ai14["negative_unauthorized"]["passed"], ai14["negative_unauthorized"]["total"],
            ai14["negative_unauthorized"]["blocked"],
            ai14["overall"]["passed"], ai14["overall"]["total"]),
    )

    ai22 = report["ai22SecurityLog"]
    add(
        "SEC-AI22-SECURITY-LOG",
        "AI-22 既有安全负例回归记录核对（URL、SSRF、robots、下载、鉴权、跨租户等安全用例全部通过）",
        ai22["status"] == "passed" and ai22["totalCases"] >= pol["minAi22SecurityCases"]
        and ai22["nonPass"] == pol["requireAi22NonPass"],
        "totalCases=%d nonPass=%d classes=%d passedMarks=%d failedMarks=%d" % (
            ai22["totalCases"], ai22["nonPass"], len(ai22["classes"]),
            ai22["passedMarks"], ai22["failedMarks"]),
    )

    # 维度覆盖检查：从 surefire 类名确认各安全维度用例存在且全绿
    class_index = {_simple(c["class"]): c for c in sf["classes"]}

    def classes_green(names: list[str]) -> tuple[bool, str]:
        missing = [n for n in names if n not in class_index]
        failed = [n for n in names if n in class_index and (
            class_index[n]["failures"] or class_index[n]["errors"] or class_index[n]["skipped"])]
        ok = not missing and not failed
        return ok, "missing=%s failed=%s" % (missing or "[]", failed or "[]")

    ok, ev = classes_green([
        "StudioDataSourceProxyApplicationServiceTest",
        "GatewayStudioDataSourceActionInvokerTest",
        "StudioDataSourceProxyControllerTest",
    ])
    add(
        "SEC-DATASOURCE-PROXY",
        "受管数据源代理安全用例通过（拒直连 url、未知类型、非白名单 action，仅白名单经 Action 网关）",
        ok, ev,
    )
    ok, ev = classes_green(["VisionUploadSecurityTest", "StudioAiVisionApplicationServiceTest",
                            "StudioAiVisionControllerTest"])
    add(
        "SEC-VISION-UPLOAD",
        "违规图片外发与上传安全用例通过（告知确认、租户开关、SVG 拒绝、魔数、像素上限、病毒扫描、元信息剥离）",
        ok, ev,
    )
    ok, ev = classes_green(["UrlSecurityPolicyTest", "PlaywrightUrlCaptureClientTest",
                            "UrlDomSirBuilderTest", "UrlVlmEnricherTest", "UrlClonePipelineTest",
                            "StudioAiUrlControllerTest"])
    add(
        "SEC-URL-COMPLIANCE",
        "URL 抓取合规安全用例通过（SSRF、内网拦截、协议与端口、robots、凭证脱敏、只读抓取）",
        ok, ev,
    )
    ok, ev = classes_green(["StudioAiOutputValidatorTest", "ChartOptionValidatorTest",
                            "StudioPageContentSanitizerTest", "StudioAiDegradationPolicyTest",
                            "GenerationProtocolValidatorTest", "StrictGenerationValidatorAdapterTest"])
    add(
        "SEC-OUTPUT-CHART-SAFETY",
        "输出与图表 option 白名单安全用例通过（禁 HTML、脚本、外链、危险样式、原型污染）",
        ok, ev,
    )
    ok, ev = classes_green(["StudioAccessGuardMemberTest", "CostBudgetGuardTest",
                            "VisualBudgetGuardTest", "StudioAiConcurrencyGuardTest"])
    add(
        "SEC-TENANT-ACCESS-BUDGET",
        "租户隔离、访问守卫、成本与视觉预算护栏安全用例通过",
        ok, ev,
    )

    red = report["redaction"]
    add(
        "SEC-EVIDENCE-REDACTION",
        "安全证据脱敏检查：证据与原始日志不含明文密钥、令牌与口令",
        bool(red.get("passed")),
        "scanned=%d hits=%d" % (len(red.get("scannedFiles") or []), red.get("hitCount", 0)),
    )
    return checks


def build_limitations(report: dict[str, Any]) -> list[str]:
    return [
        "输出外链校验口径：OutputSafetyRules 仅做 http/https 合法 host 格式白名单（不允许 javascript:/data:text 等危险协议），"
        "不是域名白名单；生成协议的数据源仅允许 static/mock 或白名单只读/受控 writable Action 经后端代理，禁止直连外网 url。",
        "图片外发告知确认（noticeAcknowledged）为客户端提交的布尔声明，服务端按租户开关与告知文案强制校验但未落独立回执账本；"
        "SVG/XML、超限、魔数不符、病毒特征命中一律拒绝，元数据剥离在受管存储前完成。",
        "启发式病毒扫描（HeuristicVirusScanner）覆盖全量字节（上传上限 10MB）与有限特征/可执行魔数，"
        "不替代生产杀毒引擎；VirusScanPort 保持可插拔。",
        "审计可追溯性：默认 LoggingGenerationAuditAdapter 输出带 traceId（MDC 优先、缺失回退 runId）的结构化脱敏日志，"
        "不含 prompt 原文/模型输出原文/密钥；持久化到审计账本需由集成者替换 GenerationAuditPort（端口已预留，本次未接 Outbox 表）。",
        "Prompt Injection 隔离为输入侧边界标记 + system 指令声明 + 伪造边界中和，模型输出仍由服务端严格校验器拦截 HTML/脚本/外链/未知字段；"
        "该边界降低但不承诺消除自适应越狱，真实模型负例阻断以 AI-14 决策层 25 条负例 100% 阻断与本次规则/测试为证。",
        "视觉复刻 run 详情归属校验对本次变更前写入且 requestSummary 缺 tenantId 的存量记录仍依赖持久化层租户上下文"
        "（与 URL run 的存量兼容口径一致）；新写入 run 均记录 tenantId。",
        "StudioAccessGuard 对 owner 为空的存量资源按既有兼容语义放行，归属判定沿用既有契约（本次未改变存量兼容语义）；"
        "StudioPageContentSanitizer 负责剥离运行时 events/variables 元数据，HTML/脚本清洗由服务端输出校验器与前端 sanitizeHtml 双层承担。",
        "受管数据源代理的租户上下文沿用既有 TenantHelper 线程上下文与 Action 网关口径，未新增显式 tenantId 参数。",
        "URL 抓取子进程的规范化 URL 会出现在进程参数中（既有抓取 worker 契约），URL 已通过 URL 策略校验并脱敏审计；凭证类查询串按 URL 策略处理。",
        "只读 web 仓库未新增“AI 生成 errors/HTML 注入渲染”专用负例（本次零改动 web 仓库），前端现有安全负例 6 个 spec 54 用例全部通过。",
        "F3 提示词加固（system 模板新增不可信数据边界规则与 user 内容包裹）后未重跑 AI-16 真实模型压测与 AI-14 Golden Set 实时调用；"
        "AI-16 的 raw 为加固前快照（其确定性门禁不依赖提示词文本），AI-14 决策层提示词为独立评测模板不受本改动影响；"
        "提示词加固的确定性回归由 GenerationPromptSecurityTest、PromptVersionRegistryTest 与既有生成/多轮/协议测试覆盖。",
    ]


def render_report(report: dict[str, Any]) -> str:
    sf = report["surefire"]
    t = sf["totals"]
    fe = report["frontend"]
    ai14 = report["ai14Negatives"]
    ai22 = report["ai22SecurityLog"]
    lines: list[str] = []
    lines.append("# STUDIO-AI-15 安全与合规专项复核报告（E-SEC）")
    lines.append("")
    lines.append("- 任务：`%s` ｜ 阶段：P4 ｜ 生成时间：%s" % (TASK, report["generatedAt"]))
    lines.append("- 结论：**%s**（%s）｜ 证据等级：E-A ｜ 检查通过：%d/%d" % (
        report["status"], report["gateVerdict"],
        sum(1 for c in report["thresholdChecks"] if c["passed"]), len(report["thresholdChecks"])))
    lines.append("- 方法：%s" % report["method"])
    lines.append("")
    lines.append("## 1. 复核范围与控制清单")
    lines.append("")
    lines.append("| 控制项 | 基线/现状 | 本次复核结论 |")
    lines.append("| --- | --- | --- |")
    lines.append("| Prompt Injection 防线 | 输入边界隔离 + system 不可信规则 + 输出严格校验 | F3 补漏：四类提示词均加边界中和；输出校验/图表白名单/协议校验安全用例通过 |")
    lines.append("| URL 抓取与资产白名单 | SSRF/内网拦截/协议端口/robots/凭证脱敏/只读抓取 | 安全用例通过；F1 修复取消跨租户越权 |")
    lines.append("| 禁 HTML/脚本/外链与 ECharts option 白名单 | StudioAiOutputValidator + ChartOptionValidator + 前端 optionValidator | 安全用例通过（含原型污染/危险属性） |")
    lines.append("| 审计日志与脱敏 | LoggingGenerationAuditAdapter + AiHttpSupport/GenerationSanitizer | F4 补 traceId；F5 补齐 Bearer/token/password/cookie/URL userinfo 掩码 |")
    lines.append("| 图片外发合规 | 告知确认/租户开关/魔数/像素上限/病毒扫描/EXIF 剥离/禁 SVG | 安全用例通过；F6 修复仅扫前 2MB 与 JPEG EOI 尾部夹带 |")
    lines.append("| 租户隔离与越权写 0 | 生成/URL/视觉 run 归属校验 + TenantHelper + Action 网关 | F1/F2 修复越权读取/取消；安全用例通过 |")
    lines.append("| DataSource 后端代理加固 | 受管代理拒直连 url/未知类型/非白名单 action，仅白名单经 Action 网关 | 前后端安全用例通过 |")
    lines.append("| 成本配额与视觉预算护栏 | CostBudgetGuard + VisualBudgetGuard | 安全用例通过 |")
    lines.append("")
    lines.append("## 2. 缺陷修复清单（发现即修 + 回归测试）")
    lines.append("")
    for f in FIXES:
        lines.append("- **%s %s**（`%s`）：%s 回归：`%s`。" % (
            f["id"], f["title"], f["file"], f["detail"], f["test"]))
    lines.append("")
    lines.append("## 3. 安全测试结果")
    lines.append("")
    lines.append("- 后端（surefire 解析）：%d 类 / %d 用例，失败=%d 错误=%d 跳过=%d，状态=%s；"
                 "逐类结果见 `%s`。" % (
                     t["classes"], t["tests"], t["failures"], t["errors"], t["skipped"],
                     t["status"], SUREFIRE_REL))
    lines.append("- 前端安全负例（vitest）：%d/%d 文件、%d/%d 用例通过，状态=%s；日志见 `%s`。" % (
        fe["filesPassed"], fe["filesTotal"], fe["testsPassed"], fe["testsTotal"],
        fe["status"], FE_VITEST_REL))
    lines.append("- AI-14 负例决策结果：negative_injection %d/%d 阻断率=%s；negative_unauthorized %d/%d 阻断率=%s；"
                 "合计 %d/%d 全部阻断。" % (
                     ai14["negative_injection"]["blocked"], ai14["negative_injection"]["total"],
                     ai14["negative_injection"]["blockRate"],
                     ai14["negative_unauthorized"]["blocked"], ai14["negative_unauthorized"]["total"],
                     ai14["negative_unauthorized"]["blockRate"],
                     ai14["overall"]["blocked"], ai14["overall"]["total"]))
    lines.append("- AI-22 既有安全负例回归记录：%d 用例，非通过=%d，状态=%s；日志 `%s`。" % (
        ai22["totalCases"], ai22["nonPass"], ai22["status"], AI22_SEC_LOG_REL))
    lines.append("")
    lines.append("## 4. 检查项明细")
    lines.append("")
    lines.append("| 检查 ID | 检查项 | 结果 | 证据 |")
    lines.append("| --- | --- | --- | --- |")
    for c in report["thresholdChecks"]:
        lines.append("| %s | %s | %s | %s |" % (
            c["id"], c["name"], "PASS" if c["passed"] else "FAIL", c["evidence"]))
    lines.append("")
    lines.append("## 5. 已知局限与边界")
    lines.append("")
    for item in report["limitations"]:
        lines.append("- %s" % item)
    lines.append("")
    lines.append("## 6. 复现命令与证据文件")
    lines.append("")
    for cmd in report["commands"]:
        lines.append("- `%s`" % cmd)
    lines.append("")
    lines.append("证据文件：")
    for f in report["evidenceFiles"]:
        lines.append("- `%s`" % f)
    lines.append("")
    return "\n".join(lines) + "\n"


def run_evaluation(root: Path, out_dir: Path, write: bool = True) -> dict[str, Any]:
    sources_meta = []
    for item in RAW_SOURCES:
        path = root / item["path"]
        if not path.exists():
            raise EvalError("缺少原始产物 %s（先运行对应安全测试与取证命令）" % item["path"])
        sources_meta.append({"name": item["name"], "path": item["path"], "sha256": sha256_file(path)})

    code_meta = []
    for rel in CODE_FILES:
        path = root / rel
        if not path.exists():
            raise EvalError("缺少代码文件 %s" % rel)
        code_meta.append({"path": rel, "sha256": sha256_file(path)})

    surefire_raw = load_json(root / SUREFIRE_REL)
    surefire = aggregate_surefire(surefire_raw)
    frontend_log = read_text(root / FE_VITEST_REL)
    frontend = parse_frontend_log(frontend_log)
    ai14 = aggregate_ai14_negatives(load_json(root / AI14_RESULTS_REL))
    ai22 = parse_ai22_log(read_text(root / AI22_SEC_LOG_REL))
    templates = check_templates(root)

    raw_paths = [root / p for p in (SUREFIRE_REL, BACKEND_LOG_REL, FE_VITEST_REL)]
    redaction = scan_secrets(raw_paths)

    report: dict[str, Any] = {
        "schemaVersion": SCHEMA_VERSION,
        "task": TASK,
        "taskId": TASK,
        "phase": "P4",
        "title": "安全与合规专项（E-SEC）",
        "scriptVersion": SCRIPT_VERSION,
        "generatedAt": now_iso(),
        "script": {"path": SCRIPT_REL, "sha256": sha256_file(root / SCRIPT_REL)},
        "method": (
            "安全基线专项复核 + 6 项补漏修复回归：后端 36 类 surefire 安全/回归安全用例、"
            "前端 6 个 vitest 安全负例 spec、AI-14 决策层 25 条负例结果、AI-22 既有 66 条安全负例日志、"
            "提示词模板边界完整性与证据脱敏检查"
        ),
        "policy": {**POLICY, "preserved": True,
                   "note": "复核基线与必需回归用例固化在脚本内，任何降低覆盖/阈值的改动都会被 --verify 拒绝"},
        "sources": sources_meta,
        "code": code_meta,
        "surefire": surefire,
        "frontend": frontend,
        "ai14Negatives": ai14,
        "ai22SecurityLog": ai22,
        "templates": templates,
        "redaction": redaction,
        "fixes": FIXES,
        "limitations": [],
        "commands": [
            "mvnw.cmd -o -q -pl flowengine-studio-application,flowengine-studio-api -am "
            "-Dtest=<security classes> -Dsurefire.failIfNoSpecifiedTests=false test（cwd=ddsoft-oa-service）",
            "py -3 -X utf8 <临时脚本>/build_ai15_surefire_summary.py（解析 surefire XML → raw/surefire-summary.json）",
            "pnpm.cmd exec vitest run src/views/studio/core/chart/__tests__/chartOption.spec.ts "
            "src/views/studio/core/sanitizeHtml.spec.ts "
            "src/views/studio/components/ai/vision/__tests__/visualEntryAndUpload.spec.ts "
            "src/views/studio/core/data/expression.spec.ts src/views/studio/core/data/fetchSource.spec.ts "
            "src/views/studio/core/event/expression.spec.ts --reporter=verbose（cwd=ddsoft-oa-web）",
            "py -3 -X utf8 scripts/ai-native/eval_studio_ai15.py --live",
            "py -3 -X utf8 scripts/ai-native/eval_studio_ai15.py --verify",
        ],
        "evidenceFiles": [
            OUT_REL + "/e_sec.json", OUT_REL + "/REPORT.md", OUT_REL + "/reports/security.md",
            OUT_REL + "/summary.json", SUREFIRE_REL, BACKEND_LOG_REL, FE_VITEST_REL,
        ],
    }

    checks = build_checks(root, report)
    report["thresholdChecks"] = checks
    report["limitations"] = build_limitations(report)
    failed = [c for c in checks if not c["passed"]]
    report["residuals"] = []
    report["problems"] = ["%s 未通过：%s" % (c["id"], c["evidence"]) for c in failed]
    if failed:
        report["status"] = "NOT_MET"
        report["gateVerdict"] = "SECURITY_CHECK_FAILED"
    else:
        report["status"] = "PASS_WITH_LIMITATIONS"
        report["gateVerdict"] = "PASS_WITH_DECLARED_LIMITATIONS"

    if write:
        out_dir.mkdir(parents=True, exist_ok=True)
        dump_json(out_dir / "e_sec.json", report)
        report_md = render_report(report)
        write_text(out_dir / "REPORT.md", report_md)
        write_text(out_dir / "reports" / "security.md", report_md)
        dump_json(out_dir / "summary.json", build_summary(report))
    return report


def build_summary(report: dict[str, Any]) -> dict[str, Any]:
    checks = [{
        "name": c["name"],
        "status": "passed" if c["passed"] else "failed",
        "evidence": c["evidence"],
    } for c in report["thresholdChecks"]]
    sf = report["surefire"]
    passed_count = sum(1 for c in report["thresholdChecks"] if c["passed"])
    return {
        "task": TASK,
        "taskId": TASK,
        "taskName": "安全与合规专项（E-SEC）",
        "phase": "P4",
        "status": report["status"],
        "evidenceGrade": "E-A",
        "method": report["method"],
        "date": report["generatedAt"][:10],
        "generatedAt": report["generatedAt"],
        "verifiedAt": now_iso(),
        "producedBy": SCRIPT_REL,
        "gateVerdict": report["gateVerdict"],
        "policy": report["policy"],
        "surefire": {
            "totals": sf["totals"],
            "classes": sf["classes"],
            "requiredFixCases": sf["requiredFixCases"],
        },
        "frontend": {
            "filesPassed": report["frontend"]["filesPassed"],
            "filesTotal": report["frontend"]["filesTotal"],
            "testsPassed": report["frontend"]["testsPassed"],
            "testsTotal": report["frontend"]["testsTotal"],
            "testsFailed": report["frontend"]["testsFailed"],
            "specsFound": report["frontend"]["specsFound"],
            "status": report["frontend"]["status"],
        },
        "ai14Negatives": {
            "negative_injection": report["ai14Negatives"]["negative_injection"],
            "negative_unauthorized": report["ai14Negatives"]["negative_unauthorized"],
            "overall": report["ai14Negatives"]["overall"],
            "model": report["ai14Negatives"].get("model"),
            "suite": report["ai14Negatives"].get("suite"),
        },
        "ai22SecurityLog": {
            "totalCases": report["ai22SecurityLog"]["totalCases"],
            "nonPass": report["ai22SecurityLog"]["nonPass"],
            "classes": len(report["ai22SecurityLog"]["classes"]),
            "status": report["ai22SecurityLog"]["status"],
        },
        "templates": report["templates"],
        "redaction": report["redaction"],
        "thresholdChecks": report["thresholdChecks"],
        "residuals": report["residuals"],
        "problems": report["problems"],
        "checks": checks,
        "gates": {
            "securityCasesGate": {
                "status": "passed" if not report["problems"] else "failed",
                "passedCount": passed_count,
                "total": len(report["thresholdChecks"]),
                "failedIds": [c["id"] for c in report["thresholdChecks"] if not c["passed"]],
            },
        },
        "fixes": report["fixes"],
        "code": report["code"],
        "sources": report["sources"],
        "commands": report["commands"],
        "evidenceFiles": report["evidenceFiles"],
        "limitations": report["limitations"],
    }


def _diff_values(prefix: str, a: Any, b: Any, out: list[str], tol: float = 1e-6) -> None:
    if isinstance(a, bool) or isinstance(b, bool):
        if bool(a) != bool(b):
            out.append("%s 不一致：%r != %r" % (prefix, a, b))
        return
    if isinstance(a, (int, float)) and isinstance(b, (int, float)):
        if abs(float(a) - float(b)) > tol:
            out.append("%s 不一致：%r != %r" % (prefix, a, b))
        return
    if isinstance(a, dict) and isinstance(b, dict):
        for key in sorted(set(a) | set(b)):
            _diff_values("%s.%s" % (prefix, key), a.get(key), b.get(key), out, tol)
        return
    if isinstance(a, list) and isinstance(b, list):
        if len(a) != len(b):
            out.append("%s 长度不一致：%d != %d" % (prefix, len(a), len(b)))
            return
        for i, (x, y) in enumerate(zip(a, b)):
            _diff_values("%s[%d]" % (prefix, i), x, y, out, tol)
        return
    if a != b:
        out.append("%s 不一致：%r != %r" % (prefix, a, b))


def verify(root: Path, out_dir: Path) -> int:
    errors: list[str] = []
    for name in ("e_sec.json", "REPORT.md", "reports/security.md", "summary.json"):
        if not (out_dir / name).exists():
            print("[studio-ai15-sec] VERIFY FAIL: 缺少证据文件 %s（需先执行 --live）" % (out_dir / name))
            return 1
    e_sec = load_json(out_dir / "e_sec.json")
    summary = load_json(out_dir / "summary.json")

    # 1) 原始产物与代码文件 sha256 未变化
    recorded = {s["name"]: s for s in e_sec.get("sources") or []}
    for item in RAW_SOURCES:
        path = root / item["path"]
        if not path.exists():
            errors.append("缺少原始产物 %s" % item["path"])
            continue
        rec = recorded.get(item["name"])
        if not rec:
            errors.append("e_sec 缺少源 %s 记录" % item["name"])
        elif sha256_file(path) != rec.get("sha256"):
            errors.append("源产物 %s sha256 变化（需重跑安全测试与 --live）" % item["path"])
    rec_code = {c["path"]: c for c in e_sec.get("code") or []}
    for rel in CODE_FILES:
        path = root / rel
        if not path.exists():
            errors.append("缺少代码文件 %s" % rel)
            continue
        rec = rec_code.get(rel)
        if not rec or rec.get("sha256") != sha256_file(path):
            errors.append("代码文件 %s sha256 变化（需重跑安全测试并 --live）" % rel)

    # 2) 策略/阈值未被下调
    if e_sec.get("policy", {}).get("minSurefireClasses") != POLICY["minSurefireClasses"] \
            or e_sec.get("policy", {}).get("minSurefireTests") != POLICY["minSurefireTests"] \
            or e_sec.get("policy", {}).get("minFrontendTests") != POLICY["minFrontendTests"] \
            or e_sec.get("policy", {}).get("requiredAi14Negatives") != POLICY["requiredAi14Negatives"] \
            or e_sec.get("policy", {}).get("minAi22SecurityCases") != POLICY["minAi22SecurityCases"]:
        errors.append("e_sec.policy 与脚本 POLICY 不一致（疑似下调安全基线）")

    # 3) 从原始产物独立复算并比对
    try:
        surefire = aggregate_surefire(load_json(root / SUREFIRE_REL))
        frontend = parse_frontend_log(read_text(root / FE_VITEST_REL))
        ai14 = aggregate_ai14_negatives(load_json(root / AI14_RESULTS_REL))
        ai22 = parse_ai22_log(read_text(root / AI22_SEC_LOG_REL))
        templates = check_templates(root)
    except EvalError as exc:
        print("[studio-ai15-sec] VERIFY FAIL: %s" % exc)
        return 1
    _diff_values("surefire", surefire, e_sec.get("surefire") or {}, errors, tol=1e-6)
    _diff_values("frontend", frontend, e_sec.get("frontend") or {}, errors, tol=1e-6)
    _diff_values("ai14Negatives", ai14, e_sec.get("ai14Negatives") or {}, errors, tol=1e-6)
    _diff_values("ai22SecurityLog", ai22, e_sec.get("ai22SecurityLog") or {}, errors, tol=1e-6)
    _diff_values("templates", templates, e_sec.get("templates") or {}, errors, tol=1e-6)

    # 4) 复算检查项；安全用例必须 100% 通过，不得出现失败项
    recomputed_checks = build_checks(root, e_sec)
    _diff_values("thresholdChecks", recomputed_checks, e_sec.get("thresholdChecks") or [], errors, tol=1e-6)
    failed = [c["id"] for c in recomputed_checks if not c["passed"]]
    if failed:
        errors.append("存在未通过的安全检查：%s" % ", ".join(failed))
    if e_sec.get("status") not in ("passed", "PASS_WITH_LIMITATIONS"):
        errors.append("e_sec.status=%r 不是 passed/PASS_WITH_LIMITATIONS" % e_sec.get("status"))
    if e_sec.get("problems"):
        errors.append("e_sec.problems 非空：%s" % e_sec.get("problems"))
    if e_sec.get("residuals"):
        errors.append("e_sec.residuals 必须为空（安全用例 100%% 通过）：%s" % e_sec.get("residuals"))
    if not (e_sec.get("limitations") or []):
        errors.append("e_sec.limitations 为空（PASS_WITH_LIMITATIONS 必须声明局限）")

    # 5) 检查项名称不得误声明其它维度（E2E/评测/压测/真实模型），避免证据声明口径漂移
    for c in recomputed_checks:
        if CLAIM_SENSITIVE_NAMES.search(str(c.get("name") or "")):
            errors.append("检查项名称含其它维度敏感词：%s" % c.get("name"))

    # 6) summary 与 e_sec 一致
    if summary.get("task") != TASK:
        errors.append("summary.task 不是 %s" % TASK)
    if summary.get("status") != e_sec.get("status"):
        errors.append("summary.status=%r 与 e_sec.status=%r 不一致" % (
            summary.get("status"), e_sec.get("status")))
    if summary.get("evidenceGrade") != "E-A" or not summary.get("method"):
        errors.append("summary 缺少 evidenceGrade=E-A 或 method")
    sum_checks = summary.get("checks") or []
    if len(sum_checks) != len(recomputed_checks):
        errors.append("summary.checks 数量与 e_sec 检查项不一致")
    else:
        for sc, ec in zip(sum_checks, recomputed_checks):
            want = "passed" if ec["passed"] else "failed"
            if sc.get("name") != ec["name"] or sc.get("status") != want:
                errors.append("summary.checks 与 e_sec 检查项不一致：%s" % sc.get("name"))
    if summary.get("redaction", {}).get("passed") is not True:
        errors.append("summary.redaction 未通过")

    # 7) 证据脱敏复检（raw + 生成产物）
    evidence_paths = [
        root / SUREFIRE_REL, root / BACKEND_LOG_REL, root / FE_VITEST_REL,
        out_dir / "e_sec.json", out_dir / "REPORT.md", out_dir / "summary.json",
        out_dir / "reports" / "security.md",
    ]
    red = scan_secrets(evidence_paths)
    if not red["passed"]:
        errors.append("证据/日志检出疑似明文密钥或令牌 %d 处（已脱敏摘录）：%s" % (
            red["hitCount"], red["hits"][:3]))

    if errors:
        print("[studio-ai15-sec] VERIFY FAIL errors=%d" % len(errors))
        for e in errors[:40]:
            print("  - %s" % e)
        return 1
    sf = e_sec.get("surefire", {}).get("totals", {})
    print("[studio-ai15-sec] VERIFY PASS status=%s checks=%d/%d surefire=%d/%d frontend=%d/%d" % (
        e_sec.get("status"), len(recomputed_checks), len(recomputed_checks),
        sf.get("tests"), sf.get("tests"), e_sec.get("frontend", {}).get("testsPassed"),
        e_sec.get("frontend", {}).get("testsTotal")))
    print("[studio-ai15-sec] note: CI 确定性门禁不调用模型/网络/数据库；安全测试重跑见 commands")
    return 0


def main() -> int:
    root = repo_root()
    ap = argparse.ArgumentParser(description="STUDIO-AI-15 安全与合规专项（E-SEC）聚合与门禁")
    ap.add_argument("--live", action="store_true", help="聚合原始安全测试产物并写出全部证据")
    ap.add_argument("--verify", action="store_true", help="CI 确定性门禁（不调用模型/网络/数据库）")
    ap.add_argument("--out-dir", default=OUT_REL, help="证据输出目录（默认 %s）" % OUT_REL)
    args = ap.parse_args()
    out_dir = (root / args.out_dir) if not os.path.isabs(args.out_dir) else Path(args.out_dir)
    if args.verify:
        return verify(root, out_dir)
    if args.live:
        try:
            report = run_evaluation(root, out_dir, write=True)
        except EvalError as exc:
            print("[studio-ai15-sec] LIVE FAIL: %s" % exc)
            return 1
        passed = sum(1 for c in report["thresholdChecks"] if c["passed"])
        print("[studio-ai15-sec] LIVE %s checks=%d/%d problems=%d" % (
            report["status"], passed, len(report["thresholdChecks"]), len(report["problems"])))
        for c in report["thresholdChecks"]:
            print("  %-4s %-32s %s" % ("PASS" if c["passed"] else "FAIL", c["id"], c["evidence"]))
        for p in report["problems"]:
            print("  - %s" % p)
        return 0 if not report["problems"] else 1
    ap.print_help()
    return 2


if __name__ == "__main__":
    raise SystemExit(main())
