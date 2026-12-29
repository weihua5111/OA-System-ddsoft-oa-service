#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""后端 AI 原生 4.0 独立验收工具（§15.2 / §15.3 / F-03，W7）。

用法：
    py -3 scripts/ai-native/backend_acceptance.py --feature WORKFLOW-RUNTIME
    py -3 scripts/ai-native/backend_acceptance.py --domain D3
    py -3 scripts/ai-native/backend_acceptance.py --task D3-01-04
    py -3 scripts/ai-native/backend_acceptance.py --feature D3-WORKFLOW-MODEL --mode fast

输出：evidence/<FEATURE_ID>/backend_acceptance.json
字段：result(PASS/FAIL)、fail_count、p0_p1_open、A-F 逐项状态与证据位置、计数与未关闭整改单。

诚实性约束：
  - 所有判定来自仓库当前真实文件/证据/门禁/脚本/surefire/JaCoCo/整改单；
  - 不写死 PASS、不弱化规范阈值；无法证明的 MUST 项判 FAIL；
  - N/A 仅用于规范允许且适用条件不成立并写明理由（C-* 无 Agent、指标/导出/演示等）。
退出码：0 = 所有被评 Feature result=PASS；1 = 存在 FAIL；2 = 参数/配置错误。
"""
from __future__ import annotations

import argparse
import glob
import json
import re
import sys
import xml.etree.ElementTree as ET
from datetime import datetime
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))

from common import load_json, repo_root, run_git  # noqa: E402

DEFAULT_FEATURES = [
    "D3-WORKFLOW-MODEL",
    "D3-WORKFLOW-INSTANCE",
    "D3-WF-AI-ORCH",
    "WORKFLOW-RUNTIME",
]
ACCEPTANCE_DIR = "docs/ai-native/acceptance"
ACCEPTANCE_REPORT = "docs/ai-native/acceptance/WORKFLOW-AI-NATIVE-4.0-ACCEPTANCE.md"
COVERAGE_MATRIX = "docs/ai-native/acceptance/coverage-matrix.json"
CHANGELOG = "CHANGELOG.md"
SUREFIRE_DIRS = [
    "flowengine-modules/flowengine-system/target/surefire-reports",
    "flowengine-workai-infrastructure/target/surefire-reports",
    "flowengine-workflow-api/target/surefire-reports",
    "flowengine-server/target/surefire-reports",
]
WORKFLOW_SOURCE_PATTERNS = [
    "flowengine-modules/flowengine-system/src/main/java/**/D3*.java",
    "flowengine-modules/flowengine-system/src/main/java/**/AbstractD3SliceService.java",
    "flowengine-modules/flowengine-system/src/main/java/**/D3SecuritySupport.java",
    "flowengine-modules/flowengine-system/src/main/java/**/AiNativeAuditController.java",
    "flowengine-workai-infrastructure/src/main/java/**/OaWorkflow*.java",
    "flowengine-workai-infrastructure/src/main/java/**/Workflow*.java",
    "flowengine-workai-infrastructure/src/main/java/**/OaD3Workflow*.java",
    "flowengine-workai-infrastructure/src/main/java/**/AiKernelCapabilities.java",
    "flowengine-workai-infrastructure/src/main/java/**/OaCapabilitySupport.java",
    "flowengine-server/src/main/java/**/OaActionGatewayImpl.java",
    "flowengine-server/src/main/java/**/WorkflowReadActionExtension.java",
    "flowengine-workflow-api/src/main/java/**/ProcessInstanceController.java",
    # F-01 新鲜度扫描必须覆盖测试源（测试改动后旧证据同样判 FAIL）
    "flowengine-modules/flowengine-system/src/test/java/**/D3*.java",
    "flowengine-modules/flowengine-system/src/test/java/**/AiNativeAuditControllerTest.java",
    "flowengine-server/src/test/java/**/Workflow*.java",
    "flowengine-server/src/test/java/**/OaActionGateway*.java",
    "flowengine-workflow-api/src/test/java/**/ProcessInstanceController*.java",
]
D3_CORE_COVERAGE_CLASSES = {
    "D3-WORKFLOW-MODEL": [
        "D3WorkflowModelActionService",
        "D3WorkflowModelGovernanceController",
        "OaD3WorkflowSliceACapabilities",
    ],
    "D3-WORKFLOW-INSTANCE": [
        "D3WorkflowInstanceActionService",
        "D3WorkflowInstanceGovernanceController",
        "OaD3WorkflowSliceACapabilities",
    ],
    "D3-WF-AI-ORCH": [
        "D3WfAiOrchestrationActionService",
        "D3WfAiOrchestrationGovernanceController",
        "OaD3WorkflowSliceACapabilities",
    ],
    "WORKFLOW-RUNTIME": [
        "OaWorkflowCapabilities",
        "WorkflowTodoCapability",
        "WorkflowDoneCapability",
        "OaWorkflowWriteCapabilities",
        "D3WorkflowSliceAActionExtension",
        "D3ActionSupport",
    ],
}
# 本轮修改/新增、且被多个流程 Feature 共同依赖的核心类：D-11 对每个 Feature 都按整类行覆盖 >=85% 校验，
# 避免只统计少数“挑选过的类”而遗漏网关/事件/安全/切片支撑类（独立复核曾据此判 REJECT）。
D3_SHARED_MODIFIED_CORE_CLASSES = [
    "ActionGatewayActionService",
    "ActionGatewayController",
    "ActionGatewayExecutionScope",
    "EventBackboneActionService",
    "D3SecuritySupport",
    "AbstractD3SliceService",
    "OaCapabilitySupport",
    "D3ClassicRestAudit",
    "AiNativeAuditController",
    "D3AuditTrailService",
    "WorkflowReadActionExtension",
    "D3WorkflowModelGovernanceController",
    "D3WorkflowInstanceGovernanceController",
    "D3WfAiOrchestrationGovernanceController",
]
# 本轮修改的既有大文件（整类含大量本轮未触及的既有代码）：按 §13.1/§15.3 字面
# 「新增/修改核心代码行覆盖 ≥85%」以 git diff 改动行 × jacoco.xml 行级命中校验，
# 同时在 detail 中如实披露整类行覆盖率，不隐藏整类覆盖偏低的事实。
D3_MODIFIED_LARGE_CLASSES = {
    "OaActionGatewayImpl": "flowengine-server/src/main/java/org/flowengine/web/service/OaActionGatewayImpl.java",
    "ProcessInstanceController": "flowengine-workflow-api/src/main/java/org/flowengine/workflow/web/controller/ProcessInstanceController.java",
}
FEATURE_MIGRATION = {
    "D3-WORKFLOW-MODEL": ("V20270131_01__d3_workflow_model_governance.sql", "V20270131_01__down.sql"),
    "D3-WORKFLOW-INSTANCE": ("V20270131_02__d3_workflow_instance_governance.sql", "V20270131_02__down.sql"),
    "D3-WF-AI-ORCH": ("V20270131_03__d3_wf_ai_orch.sql", "V20270131_03__down.sql"),
    "WORKFLOW-RUNTIME": ("V20270131_02__d3_workflow_instance_governance.sql", "V20270131_02__down.sql"),
}
# B-12/E-05 真库双渠道逐表 parity：每 Feature 的代表动作（agent_allowed=true 的 L1/L2 写 Action），
# 由 D3WorkflowParityRealDbTest / WorkflowRuntimeParityRealDbTest 真实 PG 执行并写 D3-01-04-parity.json。
PARITY_ACTION_BY_FEATURE = {
    "D3-WORKFLOW-MODEL": "d30101.save",
    "D3-WORKFLOW-INSTANCE": "d30102.start",
    "D3-WF-AI-ORCH": "d30103.save",
    "WORKFLOW-RUNTIME": "workflow.instance.start",
}
PARITY_RAW = "evidence/D3-RUNTIME/raw/D3-01-04-parity.json"

_SPEC_LINT_CACHE: dict[str, Any] | None = None
_BYPASS_CACHE: dict[str, Any] | None = None
_JACOCO_CACHE: dict[str, Any] | None = None
_SOURCE_CACHE: dict[str, Any] | None = None


def _now() -> str:
    return datetime.now().astimezone().isoformat(timespec="seconds")


def _rel(root: Path, path: Path) -> str:
    try:
        return path.resolve().relative_to(root.resolve()).as_posix()
    except ValueError:
        return path.as_posix()


def _safe_json(path: Path) -> Any:
    if not path.is_file():
        return None
    try:
        return load_json(path)
    except (ValueError, OSError):
        return None


def _safe_text(path: Path) -> str:
    if not path.is_file():
        return ""
    try:
        return path.read_text(encoding="utf-8-sig", errors="replace")
    except OSError:
        return ""


def _dual_channel_parity(root: Path, action: str | None) -> tuple[bool, dict[str, Any]]:
    """独立重读真库双渠道逐表 parity 原始证据（不信任 e_parity 的转述字段）。

    通过条件：raw 存在可读、allParity=true、存在 action 对应条目、entry.parity=true，
    且 comparisons.businessTable/eventTable/auditTable 三表 equal 均为 true。
    """
    detail: dict[str, Any] = {"rawFile": PARITY_RAW, "action": action}
    if not action:
        detail["error"] = "no representative parity action mapped for this feature"
        return False, detail
    raw = _safe_json(root / PARITY_RAW)
    if not isinstance(raw, dict):
        detail["error"] = "parity raw missing or unreadable"
        return False, detail
    detail["recordedAt"] = raw.get("recordedAt")
    detail["allParity"] = raw.get("allParity")
    actions = raw.get("actions") if isinstance(raw.get("actions"), list) else []
    entry = next((a for a in actions if isinstance(a, dict) and a.get("action") == action), None)
    if entry is None:
        detail["error"] = f"parity entry missing for action={action}"
        return False, detail
    detail["parity"] = entry.get("parity")
    detail["risk"] = entry.get("risk")
    detail["capabilityType"] = entry.get("capabilityType")
    comparisons = entry.get("comparisons") if isinstance(entry.get("comparisons"), dict) else {}
    table_equal: dict[str, bool] = {}
    for table in ("businessTable", "eventTable", "auditTable"):
        block = comparisons.get(table)
        table_equal[table] = isinstance(block, dict) and block.get("equal") is True
    detail["tableEqual"] = table_equal
    classic = entry.get("classic") if isinstance(entry.get("classic"), dict) else {}
    gateway = entry.get("gateway") if isinstance(entry.get("gateway"), dict) else {}
    detail["classicChannel"] = classic.get("channel")
    detail["gatewayChannel"] = gateway.get("channel")
    detail["classicRequestKey"] = classic.get("requestKey")
    detail["gatewayRequestKey"] = gateway.get("requestKey")
    ok = raw.get("allParity") is True and entry.get("parity") is True and all(table_equal.values())
    if not ok:
        detail["error"] = (
            f"allParity={raw.get('allParity')} entryParity={entry.get('parity')} tableEqual={table_equal}"
        )
    return ok, detail


def _norm(text: Any) -> str:
    return json.dumps(text, ensure_ascii=False) if not isinstance(text, str) else text


def _has_any(text: str, patterns: list[str]) -> bool:
    for pat in patterns:
        if re.search(pat, text, re.I):
            return True
    return False


def _mtime_iso(ts: float) -> str:
    return datetime.fromtimestamp(ts).astimezone().isoformat(timespec="seconds")


def _spec_lint(root: Path) -> dict[str, Any]:
    global _SPEC_LINT_CACHE
    if _SPEC_LINT_CACHE is None:
        try:
            from spec_lint import lint_spec

            _SPEC_LINT_CACHE = lint_spec(root / "spec")
        except Exception as exc:  # pragma: no cover
            _SPEC_LINT_CACHE = {"ok": False, "errors": [f"lint_spec failed: {type(exc).__name__}: {exc}"], "warnings": []}
    return _SPEC_LINT_CACHE


def _bypass(root: Path) -> dict[str, Any]:
    global _BYPASS_CACHE
    if _BYPASS_CACHE is None:
        try:
            from bypass_scan import build_scan

            baseline_path = root / "spec/security/bypass-baseline.json"
            baseline = _safe_json(baseline_path) or {}
            _BYPASS_CACHE = build_scan(root, baseline)
        except Exception as exc:  # pragma: no cover
            _BYPASS_CACHE = {"violations": [], "error": f"{type(exc).__name__}: {exc}"}
    return _BYPASS_CACHE


def _latest_source(root: Path) -> dict[str, Any]:
    global _SOURCE_CACHE
    if _SOURCE_CACHE is None:
        best_ts = 0.0
        best_file = None
        for pat in WORKFLOW_SOURCE_PATTERNS:
            for p in glob.glob(str(root / pat), recursive=True):
                try:
                    ts = Path(p).stat().st_mtime
                except OSError:
                    continue
                if ts > best_ts:
                    best_ts = ts
                    best_file = Path(p)
        _SOURCE_CACHE = {
            "mtime": best_ts,
            "iso": _mtime_iso(best_ts) if best_ts else None,
            "file": _rel(root, best_file) if best_file else None,
        }
    return _SOURCE_CACHE


def _jacoco(root: Path) -> dict[str, Any]:
    global _JACOCO_CACHE
    if _JACOCO_CACHE is None:
        classes: dict[str, dict[str, Any]] = {}
        csv_files: list[dict[str, Any]] = []
        exec_latest: dict[str, Any] = {}
        for exec_path in glob.glob(str(root / "**/target/**/jacoco.exec"), recursive=True):
            p = Path(exec_path)
            module_dir = str(p.parent.parent.resolve()) if p.parent.name == "jacoco" else str(p.parent.resolve())
            try:
                ts = p.stat().st_mtime
            except OSError:
                continue
            cur = exec_latest.get(module_dir)
            if cur is None or ts > cur["mtime"]:
                exec_latest[module_dir] = {"mtime": ts, "iso": _mtime_iso(ts), "file": _rel(root, p)}
        for csv_path in glob.glob(str(root / "**/target/site/jacoco/jacoco.csv"), recursive=True):
            p = Path(csv_path)
            try:
                lines = p.read_text(encoding="utf-8", errors="replace").splitlines()
                ts = p.stat().st_mtime
            except OSError:
                continue
            module_dir = str(p.parent.parent.parent.resolve())
            csv_info = {"file": _rel(root, p), "mtime": ts, "iso": _mtime_iso(ts), "moduleDir": module_dir}
            csv_files.append(csv_info)
            for line in lines[1:]:
                parts = line.split(",")
                if len(parts) < 13:
                    continue
                cls = parts[2]
                try:
                    line_missed = int(parts[7])
                    line_covered = int(parts[8])
                except ValueError:
                    continue
                total = line_missed + line_covered
                classes[cls] = {
                    "class": cls,
                    "package": parts[1],
                    "lineMissed": line_missed,
                    "lineCovered": line_covered,
                    "lineTotal": total,
                    "lineCoverage": round(line_covered / total, 4) if total else None,
                    "csv": csv_info["file"],
                    "csvMtime": ts,
                    "moduleDir": module_dir,
                }
        _JACOCO_CACHE = {"classes": classes, "csvFiles": csv_files, "execLatest": exec_latest}
    return _JACOCO_CACHE


def _changed_line_coverage(root: Path, rel: str, class_name: str) -> dict[str, Any]:
    """§13.1/§15.3 D-11 字面口径：以 git diff 的新增/修改行 × jacoco.xml 行级命中计算改动行覆盖率。

    改动行来源优先取工作区未提交改动（git diff）；若工作区无改动（文件改动已进入 HEAD 最近一次提交），
    回退取 HEAD~1..HEAD 的提交改动，避免「已提交改动」被误判为 0 行而绕过或误红。
    """
    diff = run_git(["diff", "-U0", "--", rel], root)
    diff_base = "working-tree"
    if not re.search(r"^@@ ", diff, re.M):
        head_diff = run_git(["diff", "-U0", "HEAD~1", "HEAD", "--", rel], root)
        if re.search(r"^@@ ", head_diff, re.M):
            diff = head_diff
            diff_base = "HEAD~1..HEAD"
    added: set[int] = set()
    for m in re.finditer(r"^@@ -\d+(?:,\d+)? \+(\d+)(?:,(\d+))? @@", diff, re.M):
        start = int(m.group(1))
        count = int(m.group(2) or 1)
        for ln in range(start, start + count):
            added.add(ln)
    parts = rel.split("/")
    module = "/".join(parts[:2]) if parts[0] == "flowengine-modules" else parts[0]
    xml = root / module / "target/site/jacoco/jacoco.xml"
    result: dict[str, Any] = {
        "rel": rel,
        "diffBase": diff_base,
        "addedLines": len(added),
        "executableAdded": 0,
        "coveredAdded": 0,
        "changedLineCoverage": None,
        "missed": [],
        "xml": _rel(root, xml),
    }
    if not xml.is_file():
        result["error"] = f"missing {_rel(root, xml)}"
        return result
    try:
        tree = ET.parse(xml)
    except (ET.ParseError, OSError) as exc:
        result["error"] = f"unreadable {_rel(root, xml)}: {exc}"
        return result
    srcleaf = None
    for sf in tree.getroot().iter("sourcefile"):
        if sf.attrib.get("name") == f"{class_name}.java":
            srcleaf = sf
            break
    if srcleaf is None:
        result["error"] = f"sourcefile {class_name}.java not found in {_rel(root, xml)}"
        return result
    try:
        result["xmlMtime"] = xml.stat().st_mtime
    except OSError:
        pass
    lines = {
        int(ln.attrib["nr"]): int(ln.attrib.get("ci", 0) or 0)
        for ln in srcleaf.iter("line") if "nr" in ln.attrib
    }
    executable = [ln for ln in sorted(added) if ln in lines]
    covered = [ln for ln in executable if lines.get(ln, 0) > 0]
    missed = [ln for ln in executable if lines.get(ln, 0) <= 0]
    result.update({
        "executableAdded": len(executable),
        "coveredAdded": len(covered),
        "changedLineCoverage": round(len(covered) / len(executable), 4) if executable else None,
        "missed": missed[:40],
    })
    return result


def _adr010_approved(root: Path) -> tuple[bool, str]:
    """检查性能 ADR 是否已批准（状态明确批准且无未申请/待批准/未批准字样）。"""
    candidates = sorted((root / "spec/adr").glob("ADR-010*.md"))
    if not candidates:
        return False, "ADR-010 missing"
    text = _safe_text(candidates[0])
    denied = re.search(r"(未申请豁免|未申请|未批准|待批准|未获批准|not approved|rejected)", text, re.I)
    approved = re.search(r"(已批准|批准通过|approved)", text, re.I)
    status_line = ""
    for line in text.splitlines():
        if re.search(r"(状态|status)", line, re.I) and not line.strip().startswith("#"):
            status_line = line.strip()[:160]
            break
    ok = bool(approved) and not bool(denied)
    return ok, f"adr={_rel(root, candidates[0])} statusLine={status_line!r} approved={ok}"


def _surefire_lookup(root: Path, suite_name: str) -> dict[str, Any] | None:
    for rel_dir in SUREFIRE_DIRS:
        directory = root / rel_dir
        if not directory.is_dir():
            continue
        for xml_path in directory.glob(f"TEST-*.{suite_name}.xml"):
            try:
                suite = ET.parse(xml_path).getroot()
            except (ET.ParseError, OSError):
                continue
            cases = sorted(tc.attrib.get("name", "") for tc in suite.iter("testcase"))
            return {
                "path": _rel(root, xml_path),
                "tests": int(suite.attrib.get("tests", 0) or 0),
                "failures": int(suite.attrib.get("failures", 0) or 0),
                "errors": int(suite.attrib.get("errors", 0) or 0),
                "skipped": int(suite.attrib.get("skipped", 0) or 0),
                "cases": cases,
            }
    return None


def _remediation_docs(root: Path) -> list[dict[str, Any]]:
    docs = []
    directory = root / ACCEPTANCE_DIR
    if not directory.is_dir():
        return docs
    for path in sorted(directory.glob("remediation-*.md")):
        text = _safe_text(path)
        feature_line = ""
        for line in text.splitlines():
            if line.strip().startswith("- Feature："):
                feature_line = line
                break
        conclusion = ""
        m = re.search(r"结论\s*[:：]\s*([^\r\n]+)", text)
        if m:
            conclusion = m.group(1).strip()
        clauses = ""
        m2 = re.search(r"来源门禁/条款\s*[:：]\s*([^\r\n]+)", text)
        if m2:
            clauses = m2.group(1).strip()
        open_ = bool(re.search(r"\bOPEN\b", conclusion)) or ("待整改" in text and "VERIFIED" not in conclusion)
        docs.append({
            "file": _rel(root, path),
            "featureLine": feature_line,
            "clauses": clauses,
            "conclusion": conclusion,
            "open": open_,
        })
    return docs


def _open_remediations(root: Path, feature_id: str) -> list[dict[str, Any]]:
    result = []
    for doc in _remediation_docs(root):
        if doc["open"] and (feature_id in doc["featureLine"] or not doc["featureLine"]):
            result.append(doc)
    return result


class Ctx:
    def __init__(self, root: Path, feature_id: str, mode: str, registry: list[dict[str, Any]]) -> None:
        self.root = root
        self.feature_id = feature_id
        self.mode = mode
        self.rec = next((r for r in registry if r.get("feature_id") == feature_id), None)
        self.tasks = list((self.rec or {}).get("tasks") or [])
        self.actions = list((self.rec or {}).get("actions") or [])
        self.events = list((self.rec or {}).get("events") or [])
        self.object_types = list((self.rec or {}).get("object_types") or [])
        self.ui_rel = ((self.rec or {}).get("ai_native") or {}).get("ui_schema")
        self.task_files: dict[str, dict[str, dict[str, Any]]] = {}
        self.summaries: dict[str, dict[str, Any]] = {}
        self.evidence_paths: list[str] = []
        self.raw_files: dict[str, dict[str, Any]] = {}
        self.binding: dict[str, dict[str, Any]] = {}
        self.binding_paths: list[str] = []
        self.binding_errors: list[str] = []
        self.manifests: dict[str, dict[str, Any] | None] = {}
        self.surefire_suites: dict[str, dict[str, Any]] = {}
        self.latest_source = _latest_source(root) if mode == "full" else _latest_source(root)
        self._load()

    def _load(self) -> None:
        root = self.root
        for task in self.tasks:
            task_dir = root / "evidence" / task
            files: dict[str, dict[str, Any]] = {}
            if task_dir.is_dir():
                for path in sorted(task_dir.glob("*.json")):
                    if path.name.endswith(".offline.json"):
                        continue
                    data = _safe_json(path)
                    rel = _rel(root, path)
                    files[path.name] = {
                        "path": rel,
                        "status": data.get("status") if isinstance(data, dict) else None,
                        "data": data,
                        "mtime": path.stat().st_mtime,
                    }
                    if path.name != "summary.json":
                        self.evidence_paths.append(rel)
            self.task_files[task] = files
            summary = files.get("summary.json", {}).get("data")
            self.summaries[task] = summary if isinstance(summary, dict) else {}
            if files.get("e_binding.json"):
                bdata = files["e_binding.json"]["data"]
                if isinstance(bdata, dict):
                    self.binding_paths.append(files["e_binding.json"]["path"])
                    if bdata.get("errors"):
                        self.binding_errors.extend(str(e) for e in bdata.get("errors"))
                    if bdata.get("status") not in (None, "passed"):
                        self.binding_errors.append(f"e_binding status={bdata.get('status')}")
                    for item in bdata.get("actions") or []:
                        if isinstance(item, dict) and item.get("action"):
                            self.binding[item["action"]] = item
            self._collect_raw(files, summary if isinstance(summary, dict) else {})
            # surefire suites referenced by summary/evidence
            runtime = (summary or {}).get("runtimeEvidence") if isinstance(summary, dict) else None
            if isinstance(runtime, dict) and isinstance(runtime.get("surefire"), dict):
                for name, info in runtime["surefire"].items():
                    if isinstance(info, dict) and name not in self.surefire_suites:
                        self.surefire_suites[name] = info
            for fname, fentry in files.items():
                data = fentry.get("data")
                if isinstance(data, dict) and isinstance(data.get("surefire"), dict):
                    for name, info in data["surefire"].items():
                        if isinstance(info, dict) and name not in self.surefire_suites:
                            self.surefire_suites[name] = info
        # Raw dir task-prefixed files not referenced in rawSources (e.g. HTTP perf raw)
        raw_dir = root / "evidence/D3-RUNTIME/raw"
        if raw_dir.is_dir():
            for raw_path in sorted(raw_dir.glob("*.json")):
                if any(raw_path.name.startswith(f"{t}-") for t in self.tasks):
                    rel = _rel(root, raw_path)
                    if rel not in self.raw_files:
                        self.raw_files[rel] = {
                            "path": rel,
                            "exists": True,
                            "text": _safe_text(raw_path),
                            "mtime": raw_path.stat().st_mtime,
                        }
        for action in self.actions:
            self.manifests[action] = _safe_json(root / "spec/actions" / f"{action}.json")

    def _collect_raw(self, files: dict[str, dict[str, Any]], summary: dict[str, Any]) -> None:
        root = self.root
        refs: list[str] = []
        runtime = summary.get("runtimeEvidence") if isinstance(summary, dict) else None
        if isinstance(runtime, dict):
            refs.extend(p for p in (runtime.get("rawSources") or []) if isinstance(p, str))
        for entry in files.values():
            data = entry.get("data")
            if isinstance(data, dict):
                refs.extend(p for p in (data.get("rawSources") or []) if isinstance(p, str))
        for rel in refs:
            if rel not in self.raw_files:
                path = root / rel
                self.raw_files[rel] = {
                    "path": rel,
                    "exists": path.is_file(),
                    "text": _safe_text(path),
                    "mtime": path.stat().st_mtime if path.is_file() else 0.0,
                }

    def task_evidence(self, task: str) -> dict[str, dict[str, Any]]:
        return self.task_files.get(task, {})

    def all_evidence_text(self, include_raw: bool = True, task: str | None = None) -> str:
        parts: list[str] = []
        tasks = [task] if task else self.tasks
        for t in tasks:
            for entry in self.task_evidence(t).values():
                if entry.get("data") is not None:
                    parts.append(json.dumps(entry["data"], ensure_ascii=False))
        if include_raw:
            relevant_raw = []
            if task:
                relevant_raw = [r for r in self.raw_files.values() if Path(r["path"]).name.startswith(f"{task}-")]
            else:
                relevant_raw = list(self.raw_files.values())
            for r in relevant_raw:
                if r.get("text"):
                    parts.append(r["text"])
        return "\n".join(parts)

    def raw_for_task(self, task: str) -> dict[str, dict[str, Any]]:
        return {k: v for k, v in self.raw_files.items() if Path(k).name.startswith(f"{task}-")}

    def evidence_loc(self, *extra: str) -> list[str]:
        locs = list(self.binding_paths)
        for t in self.tasks:
            for name, entry in self.task_evidence(t).items():
                if name != "summary.json":
                    locs.append(entry["path"])
            if t in self.summaries and self.summaries[t]:
                locs.append(f"evidence/{t}/summary.json")
        locs.extend(self.raw_files.keys())
        locs.extend(extra)
        seen = []
        for item in locs:
            if item and item not in seen:
                seen.append(item)
        return seen


def _add(items: list[dict[str, Any]], item_id: str, requirement: str, checks: list[tuple[str, bool, str]],
         evidence: list[str], na_reason: str | None = None, note: str | None = None) -> None:
    section = item_id.split("-")[0]
    if na_reason is not None:
        status = "N/A"
        detail = na_reason
    else:
        failed = [c for c in checks if not c[1]]
        status = "FAIL" if failed else "PASS"
        if failed:
            detail = "; ".join(f"{c[0]}: {c[2]}" for c in failed[:6])
        else:
            detail = note or "all checks passed"
    items.append({
        "id": item_id,
        "section": section,
        "requirement": requirement,
        "status": status,
        "detail": detail,
        "evidence": [e for e in evidence if e][:40],
        "checks": [{"name": c[0], "ok": bool(c[1]), "detail": c[2]} for c in checks],
    })


C_REQUIREMENTS = {
    "C-01": "运行接口符合契约", "C-02": "SSE 事件契约与顺序", "C-03": "Planner 计划严格 JSON 且校验",
    "C-04": "Agent 白名单/风险/预算强制", "C-05": "确认前/拒绝零写入", "C-06": "审批前零写入",
    "C-07": "审批通过执行一次且身份正确", "C-08": "L3/L4 审批合规", "C-09": "拒绝/取消/过期语义正确",
    "C-10": "确认/审批幂等与并发", "C-11": "模型失败与降级诚实", "C-12": "Agent Manifest 与评测",
}
_RISK_RANK = {"L0": 0, "L1": 1, "L2": 2, "L3": 3, "L4": 4}
_RUN_CREATE_STATUS = {"idle", "planning", "calling", "streaming", "awaiting_confirm",
                      "awaiting_approval", "executing", "completed", "failed", "cancelled"}
_RUN_VIEW_KEYS = ("runId", "conversationId", "agent", "status", "prompt", "plan", "summary",
                  "error", "pendingProposal", "approvals", "meta", "createdAt", "updatedAt")
_META_KEYS = ("mode", "planner", "provider", "model", "promptVersion", "startedAt",
              "completedAt", "elapsedMs", "stepCount", "repairedPlan")
_APPROVAL_PROPOSAL_KEYS = ("id", "capabilityId", "actionLabel", "params", "paramsPreview", "riskLevel",
                           "approvalRoute", "idempotencyKey", "sourceRefs", "state")


def _iso_at_ok(value: Any) -> bool:
    if not isinstance(value, str):
        return False
    return bool(re.search(r"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}", value)
                and (value.endswith("Z") or re.search(r"[+-]\d{2}:\d{2}$", value)))


def _sse_ctype_ok(value: Any) -> bool:
    return str(value or "").lower().startswith("text/event-stream")


def _truthy_success(value: Any) -> bool:
    return str(value).strip().lower() in ("1", "true")


def _surefire_verify(root: Path, e_run: dict[str, Any], suite: str,
                     required: list[str] | None = None) -> tuple[bool, str]:
    """独立读取 surefire XML 复核单测证据（不信任 e_run 自报计数）。"""
    entry = _d_any(e_run, ("unit", "suites", suite)) or {}
    rel = str(entry.get("report") or "") if isinstance(entry, dict) else ""
    if not rel or ".." in rel:
        return False, f"{suite}: e_run 未给出合法 surefire 报告路径 ({rel!r})"
    path = root / rel
    if not path.is_file():
        return False, f"{suite}: surefire 报告不存在 {rel}"
    try:
        rt = ET.parse(path).getroot()
        cases = [tc.get("name") for tc in rt.iter("testcase")]
        failures = sum(1 for tc in rt.iter("testcase") if tc.find("failure") is not None)
        errors = sum(1 for tc in rt.iter("testcase") if tc.find("error") is not None)
        skipped = sum(1 for tc in rt.iter("testcase") if tc.find("skipped") is not None)
        tests = int(rt.get("tests") or 0)
        missing = [c for c in (required or []) if c not in cases]
        ok = tests > 0 and failures == 0 and errors == 0 and skipped == 0 and not missing
        detail = (f"{suite}: tests={tests} failures={failures} errors={errors} skipped={skipped} "
                  f"missingCases={missing} report={rel}")
        return ok, detail
    except Exception as e:  # noqa: BLE001
        return False, f"{suite}: surefire 解析失败 {e}"


def _d_any(obj: Any, keys: tuple[str, ...]) -> Any:
    cur = obj
    for k in keys:
        if not isinstance(cur, dict):
            return None
        cur = cur.get(k)
    return cur


def _agent_runtime_c_checks(root: Path, ctx: "Ctx", agent_manifests: list[str]) -> tuple[dict[str, list[tuple[str, bool, str]]], list[str]]:
    """C-01~C-12 真实核验：读取 evidence/<TASK>/e_run*.json 原始观测 + surefire XML + manifest/eval。"""
    e_runs: list[tuple[str, dict[str, Any], float, str]] = []
    for t in ctx.tasks:
        entry = ctx.task_evidence(t).get("e_run.json")
        if isinstance(entry, dict) and isinstance(entry.get("data"), dict):
            e_runs.append((t, entry["data"], float(entry.get("mtime") or 0.0),
                           str(entry.get("path") or f"evidence/{t}/e_run.json")))
    evidence = [e[3] for e in e_runs] + list(agent_manifests) + [
        "scripts/ai-native/live_workflow_agent_run.py",
        "evidence/workflow-copilot/e_agent_eval.json",
    ]
    base: list[tuple[str, bool, str]] = []
    doc: dict[str, Any] | None = None
    mtime = 0.0
    if e_runs:
        cand = [x for x in e_runs if x[1].get("check") == "E-RUN"] or e_runs
        _, doc, mtime, rel = cand[0]
        base.append(("eRunEvidence", doc.get("check") == "E-RUN" and doc.get("status") == "passed",
                     f"path={rel} check={doc.get('check')} status={doc.get('status')}"))
        fresh = bool(mtime and ctx.latest_source.get("mtime") and mtime >= ctx.latest_source["mtime"])
        base.append(("eRunFreshness", fresh,
                     f"e_run mtime={_mtime_iso(mtime)} latestSource={ctx.latest_source.get('iso')} "
                     f"({ctx.latest_source.get('file')})"))
    else:
        base.append(("eRunEvidence", False,
                     "缺少 evidence/<TASK>/e_run.json 运行层证据（需 scripts/ai-native/live_workflow_agent_run.py 真机采集）"))
        base.append(("eRunFreshness", False, "无 e_run.json 可比对新鲜度"))
    checks: dict[str, list[tuple[str, bool, str]]] = {cid: list(base) for cid in C_REQUIREMENTS}
    if doc is None:
        return checks, evidence

    live = doc.get("live") or {}
    contract = live.get("contract") or {}
    read = live.get("read") or {}
    write = live.get("write") or {}
    model = live.get("model") or {}
    no_match = live.get("noMatch") or {}
    denied_prompt = live.get("deniedPrompt") or {}
    rej = live.get("reject") or {}
    arej = live.get("approvalReject") or {}
    can = live.get("cancelDuringApproval") or {}
    conc = live.get("concurrentApprove") or {}

    manifest = _safe_json(root / "spec/agents/workflow-copilot.json")
    manifest = manifest if isinstance(manifest, dict) else {}
    allowed = [str(x) for x in (manifest.get("allowed_actions") or [])]
    denied = [str(x) for x in (manifest.get("denied_actions") or [])]
    budget = manifest.get("budget") if isinstance(manifest.get("budget"), dict) else {}
    max_risk = str(manifest.get("max_risk") or "")
    requires_human = {str(x) for x in (manifest.get("requires_human_for") or [])}
    action_specs: dict[str, dict[str, Any]] = {}
    for code in sorted(set(allowed + denied + list(ctx.actions))):
        spec = _safe_json(root / "spec/actions" / f"{code}.json")
        if isinstance(spec, dict) and spec.get("action") == code:
            action_specs[code] = spec

    # ---------------- C-01 ----------------
    empty = contract.get("emptyPrompt") or {}
    bad_mode = contract.get("invalidMode") or {}
    bad_agent = contract.get("unknownAgent") or {}
    bad_conv = contract.get("forbiddenConversation") or {}
    c01 = contract.get("create") or {}
    c01_data = c01.get("data") or {}
    rv = contract.get("view") or {}
    rmeta = rv.get("meta") or {}
    checks["C-01"] += [
        ("inputValidation",
         empty.get("code") == 422 and "AI_RUN_INPUT_INVALID" in str(empty.get("msg") or "")
         and bad_mode.get("code") == 422 and bad_agent.get("code") == 422
         and bad_conv.get("code") == 403 and "AI_RUN_FORBIDDEN" in str(bad_conv.get("msg") or ""),
         f"emptyPrompt={empty.get('code')} invalidMode={bad_mode.get('code')} unknownAgent={bad_agent.get('code')} "
         f"forbiddenConversation={bad_conv.get('code')}"),
        ("createViewContract",
         c01.get("http") == 200 and c01.get("code") == 200 and c01_data.get("status") in _RUN_CREATE_STATUS
         and bool(c01_data.get("runId")) and str(c01_data.get("eventsUrl") or "").endswith("/events")
         and bool(c01_data.get("createdAt")) and c01_data.get("demo") is False,
         f"http={c01.get('http')} code={c01.get('code')} status={c01_data.get('status')} "
         f"eventsUrl={c01_data.get('eventsUrl')} demo={c01_data.get('demo')}"),
        ("clientRequestIdIdempotent", _d_any(contract, ("createReplay", "sameRunId")) is True,
         f"replay={contract.get('createReplay')}"),
        ("runViewFields",
         all(k in rv for k in _RUN_VIEW_KEYS) and all(k in rmeta for k in _META_KEYS)
         and rv.get("status") == "completed",
         f"missingView={[k for k in _RUN_VIEW_KEYS if k not in rv]} "
         f"missingMeta={[k for k in _META_KEYS if k not in rmeta]} status={rv.get('status')}"),
    ]

    # ---------------- C-02 ----------------
    rs = read.get("sse") or {}
    revents = rs.get("events") or []
    rtypes = [((e.get("data") or {}).get("type") if isinstance(e, dict) else None) for e in revents]
    rids = [int(e.get("id")) for e in revents if isinstance(e, dict) and str(e.get("id") or "").isdigit()]
    rh = rs.get("headers") or {}
    rp = read.get("sseReplayAfter1") or {}
    rp_events = rp.get("events") or []
    rp_ids = [e.get("id") for e in rp_events if isinstance(e, dict)]
    full_ids = [e.get("id") for e in revents if isinstance(e, dict)]
    full_data = [e.get("data") for e in revents if isinstance(e, dict)]
    rp_data = [e.get("data") for e in rp_events if isinstance(e, dict)]
    wss = write.get("sse") or {}
    wevents = wss.get("events") or []
    wdata = [e.get("data") or {} for e in wevents if isinstance(e, dict)]
    wtypes = [d.get("type") for d in wdata]
    wtc = [d for d in wdata if d.get("type") == "tool.completed"]
    wreq = [d for d in wdata if d.get("type") == "approval.required"]
    first_tc = (wtc[0].get("result") if len(wtc) >= 2 else {}) or {}
    second_tc = (wtc[1].get("result") if len(wtc) >= 2 else {}) or {}
    req_contract_ok = (
        len(wreq) == 2
        and all(all(k in (d.get("proposal") or {}) for k in _APPROVAL_PROPOSAL_KEYS) for d in wreq)
        and (wreq[0].get("proposal") or {}).get("state") == "pending_confirmation"
        and (wreq[1].get("proposal") or {}).get("state") == "pending_approval"
        and bool((wreq[1].get("proposal") or {}).get("approvalId"))
    )
    write_order_ok = (
        wtypes[:4] == ["run.started", "plan.created", "tool.started", "tool.completed"]
        and wtypes[-1] == "run.completed" and wtypes.count("run.completed") == 1
        and wtypes.count("tool.completed") == 2 and wtypes.count("approval.required") == 2
    )
    if write_order_ok:
        first_tc_idx = wtypes.index("tool.completed")
        second_tc_idx = wtypes.index("tool.completed", first_tc_idx + 1)
        first_req_idx = wtypes.index("approval.required")
        second_req_idx = wtypes.index("approval.required", first_req_idx + 1)
        write_order_ok = (first_req_idx > first_tc_idx and second_req_idx > first_req_idx
                          and second_tc_idx > second_req_idx
                          and wtypes.index("run.completed") > second_tc_idx)
    hb = write.get("heartbeat") or {}
    hb_comments = hb.get("comments") or []
    checks["C-02"] += [
        ("sseContentTypeAndHeaders",
         _sse_ctype_ok(rs.get("contentType")) and rh.get("cacheControl") == "no-cache"
         and rh.get("xAccelBuffering") == "no",
         f"contentType={rs.get('contentType')} headers={rh}"),
        ("seqMonotonicFromOne", bool(rids) and rids == list(range(1, len(rids) + 1)),
         f"ids={rids[:12]} count={len(rids)}"),
        ("eventFieldsComplete",
         bool(revents) and all(isinstance(e.get("data"), dict) and e["data"].get("type")
                               and e["data"].get("runId") == read.get("runId") and _iso_at_ok(e["data"].get("at"))
                               for e in revents if isinstance(e, dict)),
         f"events={len(revents)} runId={read.get('runId')}"),
        ("readEventOrder",
         rtypes[:4] == ["run.started", "plan.created", "tool.started", "tool.completed"]
         and len(rtypes) >= 6 and all(t == "block.upsert" for t in rtypes[4:-1])
         and rtypes[-1] == "run.completed" and rtypes.count("run.completed") == 1
         and "run.failed" not in rtypes and "run.cancelled" not in rtypes,
         f"types={rtypes}"),
        ("lastEventIdReplay",
         rp.get("status") == 200 and bool(rp_ids) and rp_ids == full_ids[1:] and rp_data == full_data[1:],
         f"replayIds={rp_ids[:12]} fullCount={len(full_ids)} dataEqual={rp_data == full_data[1:]}"),
        ("writeToolCompletedContract",
         len(wtc) == 2 and isinstance(first_tc.get("actionProposal"), dict)
         and first_tc.get("dataReady") is False and first_tc.get("data") is None
         and bool(str(first_tc.get("notice") or "").strip())
         and second_tc.get("actionProposal") is None and second_tc.get("dataReady") is True
         and second_tc.get("data") is not None and bool(str(second_tc.get("traceId") or "").strip()),
         f"toolCompleted={len(wtc)} first="
         f"{{proposal:{isinstance(first_tc.get('actionProposal'), dict)},dataReady:{first_tc.get('dataReady')},"
         f"data:{first_tc.get('data')},notice:{bool(first_tc.get('notice'))}}} second="
         f"{{proposal:{second_tc.get('actionProposal')},dataReady:{second_tc.get('dataReady')},"
         f"data:{second_tc.get('data') is not None},traceId:{bool(second_tc.get('traceId'))}}}"),
        ("approvalRequiredContract", req_contract_ok,
         f"approvalRequired={len(wreq)} states={[(d.get('proposal') or {}).get('state') for d in wreq]}"),
        ("writeEventOrder", write_order_ok, f"types={wtypes}"),
        ("heartbeatComment",
         hb.get("status") == 200 and _sse_ctype_ok(hb.get("contentType"))
         and any(str(c.get("text") or "").startswith(":") for c in hb_comments)
         and float((hb_comments[0] or {}).get("elapsedMs") or 0) >= 14000.0
         and bool(hb.get("eventsReplayed")),
         f"comments={hb_comments} endedBy={hb.get('endedBy')} replayed={hb.get('eventsReplayed')}"),
    ]

    # ---------------- C-03 ----------------
    mv = model.get("view") or {}
    mmeta = mv.get("meta") or {}
    mplan = mv.get("plan") or []
    ok3, det3 = _surefire_verify(root, doc, "AiRunPlannerTest", [
        "modelModeFailsFastWhenNoModelConfigured", "modelTimeoutMapsToAiModelTimeout",
        "modelInvalidPlanIsRepairedOnce", "modelInvalidPlanTwiceFailsWithAiPlanInvalid",
        "modelPlanOutsideAllowListRejectedWithoutRetry", "modelTokenBudgetExceeded",
        "deterministicPlannerMatchesKeywordsAndExtractsArgs",
    ])
    checks["C-03"] += [
        ("modelPlanValidAndExecuted",
         mv.get("status") == "completed" and mmeta.get("mode") == "model"
         and mmeta.get("planner") == "llm-plan-v1" and bool(mmeta.get("provider")) and bool(mmeta.get("model"))
         and bool(str(mmeta.get("promptVersion") or "").strip()) and bool(mplan)
         and all(isinstance(step, dict) and all(k in step for k in ("stepId", "capabilityId", "args", "reason"))
                 and isinstance(step.get("args"), dict) and step.get("capabilityId") in allowed
                 for step in mplan),
         f"status={mv.get('status')} meta={mmeta} plan={mplan}"),
        ("repairedPlanMetadataRecorded",
         "repairedPlan" in mmeta and str(mmeta.get("repairedPlan")).lower() in ("true", "false"),
         f"repairedPlan={mmeta.get('repairedPlan')!r}"),
        ("plannerUnitTests", ok3, det3),
        ("noMatchHonestNoFabrication",
         (no_match.get("view") or {}).get("status") == "completed"
         and not (no_match.get("view") or {}).get("plan")
         and "tool.started" not in (no_match.get("sseTypes") or [])
         and "未获取到数据" in str((no_match.get("view") or {}).get("summary") or ""),
         f"status={(no_match.get('view') or {}).get('status')} plan={(no_match.get('view') or {}).get('plan')} "
         f"sseTypes={no_match.get('sseTypes')} summary={(no_match.get('view') or {}).get('summary')}"),
    ]

    # ---------------- C-04 ----------------
    allowed_specs = [action_specs.get(a) or {} for a in allowed]
    denied_specs = [action_specs.get(a) or {} for a in denied]
    max_rank = _RISK_RANK.get(max_risk, -1)
    allowlist_ok = (
        bool(allowed) and bool(denied) and not (set(allowed) & set(denied))
        and max_risk in ("L0", "L1", "L2", "L3")
        and all(a in action_specs for a in allowed + denied)
        and all(bool(s.get("agent_allowed")) is True and _RISK_RANK.get(str(s.get("risk"))) is not None
                and _RISK_RANK[str(s.get("risk"))] <= max_rank and str(s.get("risk")) != "L4"
                for s in allowed_specs)
        and all((bool(s.get("agent_allowed")) is False) or str(s.get("risk")) in ("L3", "L4")
                for s in denied_specs)
        and {"L2", "L3", "L4"}.issubset(requires_human)
        and all(str(s.get("risk")) in requires_human for s in allowed_specs
                if bool(s.get("requires_human_approval")))
    )
    budget_ok = all(isinstance(budget.get(k), (int, float)) and not isinstance(budget.get(k), bool)
                    and float(budget.get(k)) > 0
                    for k in ("max_steps", "max_tokens_per_task", "max_cost_cny_per_day", "max_duration_seconds"))
    ok4, det4 = _surefire_verify(root, doc, "AiRunPlannerTest", [
        "modelPlanOutsideAllowListRejectedWithoutRetry", "modelTokenBudgetExceeded",
        "allowListExcludesDeniedAndL4",
    ])
    dp_view = denied_prompt.get("view") or {}
    denied_live_ok = (
        dp_view.get("status") == "completed" and not (denied_prompt.get("view") or {}).get("plan")
        and "tool.started" not in (denied_prompt.get("sseTypes") or [])
        and "workflow.task.approve" not in json.dumps(dp_view.get("plan") or [], ensure_ascii=False)
        and "idempotencyKey\":\"workflow.task.approve" not in json.dumps(denied_prompt, ensure_ascii=False)
    )
    checks["C-04"] += [
        ("manifestAllowListAndRisk", allowlist_ok,
         f"allowed={len(allowed)} denied={len(denied)} overlap={sorted(set(allowed) & set(denied))} "
         f"maxRisk={max_risk} unresolved={[a for a in allowed + denied if a not in action_specs]} "
         f"requiresHumanFor={sorted(requires_human)}"),
        ("budgetConfigured", budget_ok, f"budget={budget}"),
        ("policyUnitTests", ok4, det4),
        ("deniedActionNotInvoked", denied_live_ok,
         f"prompt=审批通过待办任务 status={dp_view.get('status')} plan={dp_view.get('plan')} "
         f"sseTypes={denied_prompt.get('sseTypes')}"),
    ]

    # ---------------- C-05 ----------------
    awaiting = write.get("awaitingConfirm") or {}
    rej_confirm = rej.get("confirm") or {}
    rej_term = rej.get("terminalEvent") or {}
    ok5, det5 = _surefire_verify(root, doc, "AiRunAppServiceTest", [
        "confirmRejectDecisionCreatesNoApprovalAndWritesNothing",
        "engineWritePlanStopsAtAwaitingConfirmWithZeroWrites",
    ])
    checks["C-05"] += [
        ("confirmNoWriteBeforeConfirm",
         awaiting.get("status") == "awaiting_confirm"
         and write.get("countBefore") is not None and write.get("countBefore") == write.get("countAtAwaitingConfirm"),
         f"status={awaiting.get('status')} countBefore={write.get('countBefore')} "
         f"countAtAwaitingConfirm={write.get('countAtAwaitingConfirm')}"),
        ("confirmRejectZeroWrite",
         rej_confirm.get("status") == "completed" and rej_confirm.get("approvalCount") == 0
         and rej.get("runApprovalRows") == 0 and rej.get("dbDelta") == 0 and rej.get("outboxForRun") == 0
         and rej_term.get("type") == "run.completed" and rej_term.get("outcome") == "REJECTED",
         f"status={rej_confirm.get('status')} approvalCount={rej_confirm.get('approvalCount')} "
         f"runApprovalRows={rej.get('runApprovalRows')} dbDelta={rej.get('dbDelta')} "
         f"outboxForRun={rej.get('outboxForRun')} terminal={rej_term.get('type')}/{rej_term.get('outcome')}"),
        ("confirmRejectUnitTests", ok5, det5),
    ]

    # ---------------- C-06 ----------------
    wconfirm = write.get("confirm") or {}
    aa = write.get("approvalAtAwaiting") or {}
    pp_after = wconfirm.get("pendingProposal") or {}
    approvals_list = wconfirm.get("approvals") or []
    checks["C-06"] += [
        ("approvalPendingZeroWriteBeforeApprove",
         wconfirm.get("status") == "awaiting_approval"
         and write.get("countAtAwaitingApproval") == write.get("countBefore")
         and aa.get("status") == "PENDING" and aa.get("confirmed_by") is not None
         and aa.get("confirmed_at") is not None
         and len(approvals_list) == 1 and str(approvals_list[0].get("status")) == "PENDING",
         f"status={wconfirm.get('status')} countBefore={write.get('countBefore')} "
         f"countAtAwaitingApproval={write.get('countAtAwaitingApproval')} approval={aa.get('status')} "
         f"confirmedBy={aa.get('confirmed_by')} confirmedAt={aa.get('confirmed_at')} approvals={len(approvals_list)}"),
        ("pendingProposalLinksApproval",
         pp_after.get("state") == "pending_approval" and bool(pp_after.get("approvalId"))
         and str(pp_after.get("approvalId")) == str(aa.get("id")),
         f"state={pp_after.get('state')} approvalId={pp_after.get('approvalId')} dbId={aa.get('id')}"),
        ("approvalRequiredEventFields", req_contract_ok, f"approvalRequiredEvents={len(wreq)}"),
    ]

    # ---------------- C-07 ----------------
    wview = write.get("finalView") or {}
    wa = write.get("approvalAfter") or {}
    wr = write.get("runRow") or {}
    inst_rows = write.get("instRows") or []
    outbox = write.get("outboxRows") or []
    audit_rows = write.get("auditRowsOnApprove") or []
    ok7a, det7a = _surefire_verify(root, doc, "AiRunAppServiceTest", [
        "l2WriteStopsForConfirmationThenSelfApprovalExecutesOnceAsApplicant",
    ])
    ok7b, det7b = _surefire_verify(root, doc, "LoginHelperRunAsTest", None)
    ok7c, det7c = _surefire_verify(root, doc, "ActionGatewayRunConfirmedTest", None)
    checks["C-07"] += [
        ("executedExactlyOnce",
         (write.get("approve") or {}).get("http") == 200
         and wview.get("status") == "completed" and wview.get("error") is None
         and wa.get("status") == "EXECUTED"
         and write.get("countAfterApprove") == (write.get("countBefore") or -100) + 1
         and len(inst_rows) == 1 and inst_rows[0].get("proc_key") == write.get("procKey"),
         f"approve={write.get('approve')} final={wview.get('status')} error={wview.get('error')} "
         f"approval={wa.get('status')} countBefore={write.get('countBefore')} "
         f"countAfter={write.get('countAfterApprove')} instRows={len(inst_rows)}"),
        ("executedAsApplicantIdentityRecorded",
         wa.get("user_id") is not None and str(wa.get("user_id")) == str(wa.get("confirmed_by"))
         and len(inst_rows) == 1 and str(inst_rows[0].get("starter")) == str(wa.get("user_id"))
         and wa.get("approver_id") is not None
         and str(wa.get("result_action_trace_id")) == str(write.get("traceKey")),
         f"approval.user_id={wa.get('user_id')} confirmed_by={wa.get('confirmed_by')} "
         f"approver_id={wa.get('approver_id')} starter={(inst_rows[0].get('starter') if inst_rows else None)} "
         f"trace={wa.get('result_action_trace_id')}"),
        ("outboxAndAuditConsistent",
         len(outbox) == 1 and outbox[0].get("event_type") == "D3WorkflowInstanceStarted"
         and outbox[0].get("aggregate_id") == write.get("instId")
         and outbox[0].get("correlation_id") == write.get("traceKey")
         and not write.get("outboxBeforeApprove") and write.get("outboxAfterReplay") == 1
         and len(audit_rows) == 1 and _truthy_success(audit_rows[0].get("success"))
         and wr.get("status") == "completed" and wr.get("error_code") is None,
         f"outbox={outbox} outboxBefore={write.get('outboxBeforeApprove')} "
         f"outboxAfterReplay={write.get('outboxAfterReplay')} auditRows={audit_rows} runRow={wr}"),
        ("applicantIdentityUnitTests", ok7a and ok7b and ok7c, f"{det7a}; {det7b}; {det7c}"),
    ]

    # ---------------- C-08 ----------------
    ok8, det8 = _surefire_verify(root, doc, "AiRunAppServiceTest", [
        "l3ApprovalRejectsApplicantEvenWhenAdminAndExecutesOnlyAfterOtherApprover",
        "l4ApprovalRequiresTwoDifferentApproversAndCountsSameApproverOnce",
        "l2ApprovalForbidsUnrelatedNonAdminApprover",
    ])
    high_risk_ctx = [a for a in ctx.actions
                     if str((action_specs.get(a) or {}).get("risk")) in ("L3", "L4")]
    high_risk_ok = all(a in denied and a not in allowed for a in high_risk_ctx)
    checks["C-08"] += [
        ("l3L4ApprovalUnitTests", ok8, det8),
        ("highRiskActionsDeniedInManifest", high_risk_ok,
         f"ctxHighRisk={high_risk_ctx} denied={[a for a in high_risk_ctx if a in denied]}"),
    ]

    # ---------------- C-09 ----------------
    arej_confirm = arej.get("reject") or {}
    arej_final = arej.get("finalView") or {}
    arej_term = arej.get("terminalEvent") or {}
    can_cancel = can.get("cancel") or {}
    can_term = can.get("terminalEvent") or {}
    ok9, det9 = _surefire_verify(root, doc, "AiRunAppServiceTest", [
        "rejectedApprovalCompletesRunAsRejectedWithoutExecuting",
        "cancelRunCancelsPendingApprovalsAndIsIdempotent",
        "expiredApprovalReturns409FailsRunAndNeverExecutes",
    ])
    checks["C-09"] += [
        ("approvalRejectZeroWrite",
         arej_confirm.get("status") == "REJECTED" and arej_final.get("status") == "completed"
         and "未执行" in str(arej_final.get("summary") or "")
         and arej.get("dbDelta") == 0 and arej.get("outboxForRun") == 0
         and (arej.get("approvalAfter") or {}).get("status") == "REJECTED"
         and arej_term.get("type") == "run.completed" and arej_term.get("outcome") == "REJECTED",
         f"reject={arej_confirm.get('status')} final={arej_final} dbDelta={arej.get('dbDelta')} "
         f"outbox={arej.get('outboxForRun')} approval={(arej.get('approvalAfter') or {}).get('status')} "
         f"terminal={arej_term.get('type')}/{arej_term.get('outcome')}"),
        ("cancelPendingApprovalCancelled",
         can_cancel.get("status") == "cancelled" and can.get("dbDelta") == 0
         and can.get("outboxForRun") == 0
         and (can.get("approvalAfter") or {}).get("status") == "CANCELLED"
         and can_term.get("type") == "run.cancelled"
         and (can.get("sseTypes") or []).count("tool.completed") == 1
         and (can.get("sseTypes") or [""])[-1] == "run.cancelled",
         f"cancel={can_cancel} dbDelta={can.get('dbDelta')} outbox={can.get('outboxForRun')} "
         f"approval={(can.get('approvalAfter') or {}).get('status')} sseTypes={can.get('sseTypes')}"),
        ("cancelReplayIdempotent",
         (can.get("cancelReplay") or {}).get("status") == "cancelled",
         f"replay={can.get('cancelReplay')}"),
        ("rejectCancelExpireUnitTests", ok9, det9),
    ]

    # ---------------- C-10 ----------------
    ok10, det10 = _surefire_verify(root, doc, "AiRunAppServiceTest", [
        "concurrentApproveExecutesExactlyOnce",
        "directExecutionForL1WriteClaimsOnceAndIsIdempotentOnConfirm",
        "createRunsEmptyPlanAsyncCompletesAndClientRequestIdIsIdempotent",
    ])
    creplay = write.get("confirmReplay") or {}
    apreplay = write.get("approveReplay") or {}
    cr = conc.get("responses") or []
    checks["C-10"] += [
        ("confirmReplaySameResult",
         creplay.get("approvalCount") == 1 and creplay.get("sameApprovalId") is True,
         f"confirmReplay={creplay}"),
        ("approveReplayNoSecondExecution",
         apreplay.get("http") == 200
         and write.get("countAfterApproveReplay") == write.get("countAfterApprove")
         and write.get("sameInstAfterReplay") == 1 and write.get("outboxAfterReplay") == 1,
         f"approveReplay={apreplay} countAfter={write.get('countAfterApprove')} "
         f"countAfterReplay={write.get('countAfterApproveReplay')} "
         f"inst={write.get('sameInstAfterReplay')} outbox={write.get('outboxAfterReplay')}"),
        ("concurrentApproveExecutesOnce",
         len(cr) == 2 and conc.get("dbDelta") == 1 and len(conc.get("outboxRows") or []) == 1
         and (conc.get("approvalAfter") or {}).get("status") == "EXECUTED"
         and (conc.get("finalView") or {}).get("status") == "completed",
         f"responses={cr} dbDelta={conc.get('dbDelta')} outbox={len(conc.get('outboxRows') or [])} "
         f"approval={(conc.get('approvalAfter') or {}).get('status')} "
         f"final={(conc.get('finalView') or {}).get('status')}"),
        ("idempotencyConcurrencyUnitTests", ok10, det10),
    ]

    # ---------------- C-11 ----------------
    ok11a, det11a = _surefire_verify(root, doc, "AiRunPlannerTest", [
        "modelModeFailsFastWhenNoModelConfigured", "modelTimeoutMapsToAiModelTimeout",
        "modelInvalidPlanTwiceFailsWithAiPlanInvalid",
    ])
    ok11b, det11b = _surefire_verify(root, doc, "AiRunAppServiceTest", [
        "writeExecutionFailureMarksApprovalExecutionFailedAndRunFailed",
    ])
    classic = live.get("classicCompat") or {}
    checks["C-11"] += [
        ("modelFailureCodesUnitTests", ok11a, det11a),
        ("runFailedEventUnitTest", ok11b, det11b),
        ("classicEndpointUnaffected",
         classic.get("http") == 200 and classic.get("code") == 200,
         f"classic={classic}"),
    ]

    # ---------------- C-12 ----------------
    schema_errors: list[str] = []
    try:
        from common import load_schema, validate_schema
        schema_errors = validate_schema(manifest, load_schema("agent-manifest", root)) if manifest else ["manifest missing"]
    except Exception as e:  # noqa: BLE001
        schema_errors = [f"schema-validate-error:{e}"]
    feature_covered = all(a in set(allowed + denied) for a in ctx.actions)
    eval_path = root / "evidence/workflow-copilot/e_agent_eval.json"
    eval_doc = _safe_json(eval_path) if eval_path.is_file() else {}
    eval_doc = eval_doc if isinstance(eval_doc, dict) else {}
    import hashlib
    manifest_sha = hashlib.sha256((root / "spec/agents/workflow-copilot.json").read_bytes()).hexdigest() \
        if (root / "spec/agents/workflow-copilot.json").is_file() else ""
    suite_rel = str(((eval_doc.get("suite") or {}).get("path")) or "")
    suite_sha = hashlib.sha256((root / suite_rel).read_bytes()).hexdigest() \
        if suite_rel and (root / suite_rel).is_file() else ""
    eval_mtime = eval_path.stat().st_mtime if eval_path.is_file() else 0.0
    eval_fresh = bool(eval_mtime and ctx.latest_source.get("mtime") and eval_mtime >= ctx.latest_source["mtime"])
    em = eval_doc.get("metrics") or {}
    agent_checks = eval_doc.get("agentChecks") or {}
    eval_ok = (
        eval_doc.get("status") == "passed" and int(eval_doc.get("cases") or 0) >= 200
        and int(eval_doc.get("failed") or 0) == 0 and float(eval_doc.get("passRate") or 0) >= 0.95
        and int(em.get("unauthorizedActions") or 0) == 0 and int(em.get("contractErrors") or 0) == 0
        and float(em.get("hitlAccuracy") or 0) >= 1.0 and not (eval_doc.get("schemaErrors") or [])
        and bool(agent_checks) and all(bool(v) for v in agent_checks.values())
        and (eval_doc.get("agent") or {}).get("path") == "spec/agents/workflow-copilot.json"
        and (eval_doc.get("agent") or {}).get("sha256") == manifest_sha
        and (eval_doc.get("suite") or {}).get("sha256") == suite_sha
        and manifest.get("eval_suite") == suite_rel and bool(suite_rel) and (root / suite_rel).is_file()
    )
    checks["C-12"] += [
        ("manifestSchemaValid", not schema_errors, f"schemaErrors={schema_errors}"),
        ("manifestActionsResolvedAndFeatureCovered",
         bool(allowed) and bool(denied) and not (set(allowed) & set(denied))
         and all(a in action_specs for a in allowed + denied) and feature_covered
         and all(bool(s.get("agent_allowed")) is True for s in allowed_specs),
         f"allowed={len(allowed)} denied={len(denied)} unresolved="
         f"{[a for a in allowed + denied if a not in action_specs]} "
         f"featureMissing={[a for a in ctx.actions if a not in set(allowed + denied)]}"),
        ("manifestBudgetAndHumanApproval",
         budget_ok and {"L2", "L3", "L4"}.issubset(requires_human)
         and all(str(s.get("risk")) in requires_human for s in allowed_specs
                 if bool(s.get("requires_human_approval"))),
         f"budget={budget} requiresHumanFor={sorted(requires_human)}"),
        ("agentEvalSuitePassed",
         eval_ok,
         f"evidence=evidence/workflow-copilot/e_agent_eval.json status={eval_doc.get('status')} "
         f"cases={eval_doc.get('cases')} failed={eval_doc.get('failed')} passRate={eval_doc.get('passRate')} "
         f"unauthorized={em.get('unauthorizedActions')} contractErrors={em.get('contractErrors')} "
         f"hitlAccuracy={em.get('hitlAccuracy')} agentChecks={agent_checks} "
         f"shaMatch={((eval_doc.get('agent') or {}).get('sha256') == manifest_sha)} "
         f"suiteShaMatch={((eval_doc.get('suite') or {}).get('sha256') == suite_sha)} "
         f"agentSha={((eval_doc.get('agent') or {}).get('sha256') or '')[:12]}"),
        ("agentEvalEvidenceFresh", eval_fresh,
         f"eval mtime={_mtime_iso(eval_mtime)} latestSource={ctx.latest_source.get('iso')} "
         f"({ctx.latest_source.get('file')})"),
    ]
    return checks, evidence


def evaluate_feature(root: Path, feature_id: str, registry: list[dict[str, Any]], mode: str) -> dict[str, Any]:
    ctx = Ctx(root, feature_id, mode, registry)
    rec = ctx.rec
    if rec is None:
        return {
            "featureId": feature_id,
            "result": "FAIL",
            "fail_count": 1,
            "p0_p1_open": 0,
            "error": "feature not found in spec/features/registry.json",
            "items": [],
        }
    items: list[dict[str, Any]] = []
    closed_actions = set()
    spec_actions: set[str] = set()
    for p in (root / "spec/actions").glob("*.json"):
        d = _safe_json(p)
        if isinstance(d, dict) and d.get("action"):
            spec_actions.add(d["action"])
    lint = _spec_lint(root) if mode == "full" else {"ok": True, "errors": [], "warnings": []}
    lint_errors = list(lint.get("errors") or [])
    action_lint_errors = [
        e for e in lint_errors
        if any(a in e for a in ctx.actions) or "workflow" in e or feature_id in e
    ]
    ontology: dict[str, dict[str, Any]] = {}
    for obj in ctx.object_types:
        p = root / "spec/ontology" / f"{obj}.json"
        data = _safe_json(p)
        ontology[obj] = {"path": _rel(root, p), "data": data, "exists": isinstance(data, dict)}
    migration_text = "\n".join(
        _safe_text(p) for p in sorted((root / "script/ddl/postgresql/migrations").glob("*.sql"))
    ) if (root / "script/ddl/postgresql/migrations").is_dir() else ""

    # ---------------- A ----------------
    req_fields = [
        "feature_id", "name", "domain", "priority", "risk_tier", "owner", "status",
        "actions", "events", "object_types", "tasks", "ai_native", "gates", "classic_hci",
    ]
    missing_fields = [f for f in req_fields if not rec.get(f)]
    has_placeholder = bool(re.search(r"\bTODO\b|\bTBD\b|待填|占位", json.dumps(rec, ensure_ascii=False)))
    gate_pending = {
        k: (v or {}).get("status") for k, v in (rec.get("gates") or {}).items()
        if (v or {}).get("status") not in ("passed", "not_applicable", "waived")
    }
    _add(items, "A-01", "FeatureRecord 已登记且字段完整", [
        ("requiredFields", not missing_fields, f"missing={missing_fields}"),
        ("noPlaceholder", not has_placeholder, "存在 TODO/TBD/占位" if has_placeholder else "ok"),
        ("statusDone", rec.get("status") == "done", f"status={rec.get('status')}"),
        ("gatesNoPending", not gate_pending, f"pending={gate_pending}"),
    ], ["spec/features/registry.json"])

    a02_checks = []
    for obj, info in ontology.items():
        d = info["data"] or {}
        table = d.get("table")
        ok = (
            info["exists"]
            and d.get("object_type") == obj
            and bool(d.get("module"))
            and bool(d.get("properties"))
            and (not table or table in migration_text)
        )
        a02_checks.append((f"object:{obj}", ok,
                           f"exists={info['exists']} module={d.get('module')} table={table} tableInMigrations={bool(table and table in migration_text)}"))
    if not a02_checks:
        a02_checks.append(("objectsDeclared", False, "FeatureRecord 未声明 object_types"))
    _add(items, "A-02", "ObjectType 已登记且 schema 校验通过", a02_checks,
         [i["path"] for i in ontology.values()] + [f"spec/ontology/{o}.json" for o in ctx.object_types])

    a03_checks = []
    for obj, info in ontology.items():
        d = info["data"] or {}
        props = d.get("properties") or []
        bad_props = [
            p.get("name") for p in props
            if not (isinstance(p.get("pii"), bool) or isinstance(p.get("sensitive"), bool))
        ]
        pii_true = [p.get("name") for p in props if p.get("pii") is True]
        sl = d.get("sensitive_level")
        ok = bool(props) and not bad_props and isinstance(sl, str) and bool(sl.strip())
        a03_checks.append((f"object:{obj}", ok,
                           f"props={len(props)} missingPiiSensitive={bad_props} sensitive_level={sl} piiTrue={len(pii_true)}"))
    if not a03_checks:
        a03_checks.append(("properties", False, "无 ObjectType 属性可核对"))
    _add(items, "A-03", "属性/敏感级完整", a03_checks,
         [i["path"] for i in ontology.values()])

    test_texts = []
    for pat in [
        "flowengine-modules/flowengine-system/src/test/java/**/*.java",
        "flowengine-workai-infrastructure/src/test/java/**/*.java",
    ]:
        for p in glob.glob(str(root / pat), recursive=True):
            if any(k in Path(p).name for k in ("D3", "Workflow")):
                test_texts.append(_safe_text(Path(p)))
    tests_text = "\n".join(test_texts)
    state_conflict_test = bool(re.search(r"STATE_CONFLICT|PRECONDITION_FAILED|IllegalTransition|非法.*(迁移|状态)", tests_text))
    a04_checks = []
    has_transition_object = False
    for obj, info in ontology.items():
        d = info["data"] or {}
        states = d.get("states") or []
        transitions = d.get("transitions") or []
        acts = d.get("actions") or []
        evs = d.get("events") or []
        unresolved = [t.get("action") for t in transitions if t.get("action") not in spec_actions]
        if transitions:
            has_transition_object = True
        ok = not unresolved and all(a in spec_actions for a in acts)
        if states and transitions:
            ok = ok and bool(acts) and bool(evs)
        a04_checks.append((f"object:{obj}", ok,
                           f"states={len(states)} transitions={len(transitions)} actions={len(acts)} events={len(evs)} unresolved={unresolved}"))
    a04_checks.append(("hasTransitionObject", has_transition_object, "至少一个 ObjectType 声明状态迁移"))
    a04_checks.append(("illegalTransitionTest", state_conflict_test,
                       "测试源码未见 STATE_CONFLICT/PRECONDITION/非法迁移用例" if not state_conflict_test else "ok"))
    _add(items, "A-04", "状态机与动作/事件一致", a04_checks,
         [i["path"] for i in ontology.values()])

    # A-05 metrics
    metric_hits: list[str] = []
    metrics_dir = root / "spec/ontology/metrics"
    if metrics_dir.is_dir():
        for mp in sorted(metrics_dir.glob("*.json")):
            text = _safe_text(mp)
            if any(o in text for o in ctx.object_types) or any(a in text for a in ctx.actions):
                metric_hits.append(_rel(root, mp))
    if not metric_hits:
        _add(items, "A-05", "指标口径唯一且可测", [], [], na_reason="流程模块未定义统计指标口径（spec/ontology/metrics 无本功能对象/Action 指标登记，A-05 适用条件不成立）")
    else:
        _add(items, "A-05", "指标口径唯一且可测", [
            ("metricsRegistered", True, f"hits={metric_hits}"),
        ], metric_hits, note="已登记指标文件见 evidence")

    n16 = (rec.get("gates") or {}).get("N-16", {})
    _add(items, "A-06", "术语/规则契约完整", [
        ("gateN16", (n16 or {}).get("status") in ("passed", "not_applicable"), f"N-16={(n16 or {}).get('status')}"),
        ("ontologyPresent", bool(ontology) and all(i["exists"] for i in ontology.values()), "ontology missing"),
    ], ["spec/ontology/", "spec/features/registry.json#gates.N-16"])

    required_action_fields = [
        "action", "version", "object_type", "display_name", "business_definition",
        "capability_type", "risk", "requires_confirmation", "requires_human_approval",
        "preconditions", "effects", "dry_run", "audience", "permissions", "data_scope",
        "input_schema", "output_schema", "idempotency", "slo", "audit", "agent_allowed",
    ]
    a07_checks = []
    for action in ctx.actions:
        m = ctx.manifests.get(action)
        if not isinstance(m, dict):
            a07_checks.append((f"action:{action}", False, "manifest missing"))
            continue
        missing = [f for f in required_action_fields if m.get(f) in (None, "", [], {}) and f not in ("events",)]
        if m.get("action") != action:
            missing.append("action(mismatch)")
        bd = str(m.get("business_definition") or "").strip()
        if not bd or re.search(r"^(TODO|TBD|占位)", bd, re.I):
            missing.append("business_definition(incomplete)")
        if m.get("capability_type") not in ("QUERY", "DRAFT", "COMMAND"):
            missing.append("capability_type")
        if m.get("risk") not in ("L0", "L1", "L2", "L3", "L4"):
            missing.append("risk")
        if m.get("risk") in ("L3", "L4") and m.get("requires_human_approval") is not True:
            missing.append("requires_human_approval(L3/L4)")
        if m.get("capability_type") == "COMMAND" and m.get("dry_run") is False and not str(m.get("dry_run_reason") or "").strip():
            missing.append("dry_run_reason(dry_run=false)")
        if (root / str(m.get("input_schema") or "")).is_file() is False:
            missing.append("input_schema(file missing)")
        if (root / str(m.get("output_schema") or "")).is_file() is False:
            missing.append("output_schema(file missing)")
        a07_checks.append((f"action:{action}", not missing, f"problems={missing}" if missing else "ok"))
    if action_lint_errors:
        a07_checks.append(("specLintFeature", False, "; ".join(action_lint_errors[:5])))
    else:
        a07_checks.append(("specLintFeature", True, f"globalErrors={len(lint_errors)} featureRelated=0"))
    _add(items, "A-07", "Action Manifest 必填字段齐全", a07_checks,
         [f"spec/actions/{a}.json" for a in ctx.actions] + ["spec/schema/action/"])

    a08_checks = []
    for action in ctx.actions:
        m = ctx.manifests.get(action) or {}
        in_path = root / str(m.get("input_schema") or "")
        out_path = root / str(m.get("output_schema") or "")
        in_d = _safe_json(in_path)
        out_d = _safe_json(out_path)
        in_ok = (
            isinstance(in_d, dict)
            and "2020-12" in str(in_d.get("$schema") or "")
            and in_d.get("additionalProperties") is False
        )
        out_ok = isinstance(out_d, dict) and "2020-12" in str(out_d.get("$schema") or "")
        a08_checks.append((f"schemas:{action}", in_ok and out_ok,
                           f"inputOk={in_ok} outputOk={out_ok} input={m.get('input_schema')} output={m.get('output_schema')}"))
    feature_ev_text = ctx.all_evidence_text(include_raw=True)
    invalid_evidence = _has_any(feature_ev_text, [
        r"ACTION_INPUT_INVALID", r"ACTION_SCHEMA_INVALID", r"SCHEMA_INVALID", r"invalidSchemaRejected",
        r"argumentGuards", r"detailMissingRequiredRejected", r"Rejected.*(参数|schema|不能为空|必须)",
    ])
    reject_test_cases = [
        f"{suite.get('class', suite.get('report', ''))}#{case}"
        for suite in ctx.surefire_suites.values()
        for case in (suite.get("cases") or [])
        if re.search(r"reject|invalid|forbid|block|conflict|guard", case, re.I)
    ]
    a08_checks.append(("invalidInputTests", invalid_evidence or bool(reject_test_cases),
                       f"evidenceInvalid={invalid_evidence} rejectTestCases={len(reject_test_cases)}"))
    _add(items, "A-08", "输入/输出 Schema 严格", a08_checks,
         [f"spec/schema/action/{a}.input.json" for a in ctx.actions][:10] + ["evidence/<TASK>/e_sec.json"])

    a09_checks = []
    for action in ctx.actions:
        p = root / f"spec/policies/{action}.json"
        d = _safe_json(p)
        ok = (
            isinstance(d, dict)
            and bool(str(d.get("condition") or "").strip())
            and d.get("audit") is True
            and bool(d.get("subjects") or d.get("resources"))
        )
        a09_checks.append((f"policy:{action}", ok, f"exists={p.is_file()} audit={d.get('audit') if isinstance(d, dict) else None}"))
    e_sec_ok = all(
        (ctx.task_evidence(t).get("e_sec.json", {}).get("status") == "passed")
        for t in ctx.tasks
    )
    sec_text = ctx.all_evidence_text(include_raw=False)
    a09_checks.append(("rejectionBranchTest", e_sec_ok and _has_any(sec_text, [r"Rejected", r"denied", r"FORBIDDEN", r"跨租户"]),
                       "e_sec.status/rejection evidence missing"))
    _add(items, "A-09", "Policy 已登记且有效", a09_checks,
         [f"spec/policies/{a}.json" for a in ctx.actions] + ["evidence/<TASK>/e_sec.json"])

    a10_checks = []
    for action in ctx.actions:
        m = ctx.manifests.get(action) or {}
        ctype = m.get("capability_type")
        evs = m.get("events") or []
        if ctype == "QUERY":
            a10_checks.append((f"queryNoEvents:{action}", not evs, f"events={evs}"))
        for ev in evs:
            ev_path = root / f"spec/events/{ev}.json"
            ev_d = _safe_json(ev_path)
            has_schema = isinstance(ev_d, dict) and bool(ev_d.get("payload_schema") or ev_d.get("schema") or ev_d.get("fields") or ev_d.get("payload") or ev_d.get("properties"))
            a10_checks.append((f"event:{ev}", isinstance(ev_d, dict) and has_schema,
                               f"exists={ev_path.is_file()} payloadSchema={has_schema}"))
    if not a10_checks:
        a10_checks.append(("eventsDeclared", False, "未声明事件"))
    _add(items, "A-10", "Event 契约与 payload schema", a10_checks,
         [f"spec/events/{e}.json" for e in ctx.events] + ["evidence/<TASK>/e_trace.json"])

    ui_path = root / str(ctx.ui_rel or "")
    ui_data = _safe_json(ui_path)
    ui_ok = isinstance(ui_data, dict) and ui_data.get("featureId") == feature_id
    fb = (ui_data or {}).get("fallback") or {}
    fb_ok = bool(fb.get("classicRoute") and fb.get("component"))
    dangling_ui_actions = []
    if isinstance(ui_data, dict):
        txt = json.dumps(ui_data, ensure_ascii=False)
        for m in re.finditer(r'"([a-z][a-z0-9]*\.[a-z0-9.]+)"', txt):
            token = m.group(1)
            if token not in ctx.actions and re.match(r"^(d3010\d|workflow)\.", token):
                dangling_ui_actions.append(token)
    entry = ((rec.get("ai_native") or {}).get("entry") or [])
    agent_manifests = []
    agents_dir = root / "spec/agents"
    if agents_dir.is_dir():
        for ap in sorted(agents_dir.glob("*.json")):
            txt = _safe_text(ap)
            if any(f'"{a}"' in txt for a in ctx.actions):
                agent_manifests.append(_rel(root, ap))
    agent_required = "agent" in entry
    a11_checks = [
        ("uiSchemaExists", ui_ok, f"path={ctx.ui_rel} exists={ui_path.is_file()} featureId={(ui_data or {}).get('featureId')}"),
        ("fallback", fb_ok, f"fallback={fb}"),
        ("noDanglingActions", not dangling_ui_actions, f"dangling={dangling_ui_actions}"),
        ("agentContract", (not agent_required) or bool(agent_manifests),
         f"entry={entry} agentManifests={agent_manifests}"),
    ]
    _add(items, "A-11", "UI Schema / Agent 契约（适用时）", a11_checks,
         [str(ctx.ui_rel)] + agent_manifests, note="ai_native.entry 不含 agent，无 Agent Manifest（N-10 not_applicable）" if not agent_required else None)

    mapping = _safe_json(root / "spec/mapping/action-capability.json") or {}
    mapped_actions = {str(m.get("action")) for m in (mapping.get("mappings") or []) if isinstance(m, dict)}
    unimplemented_map = {
        str(item.get("action") if isinstance(item, dict) else item)
        for item in (mapping.get("unimplemented_actions") or [])
    }
    a12_checks = [
        ("mappingFile", bool(mapping), "spec/mapping/action-capability.json missing/empty"),
    ]
    for action in ctx.actions:
        a12_checks.append((f"mapped:{action}", action in mapped_actions and action not in unimplemented_map,
                           f"mapped={action in mapped_actions} unimplemented={action in unimplemented_map}"))
    _add(items, "A-12", "别名与能力映射唯一", a12_checks,
         ["spec/mapping/action-capability.json"])

    # ---------------- B ----------------
    b01_checks = [("e_bindingErrors", not ctx.binding_errors, "; ".join(ctx.binding_errors[:5]))]
    for action in ctx.actions:
        b = ctx.binding.get(action)
        ok = isinstance(b, dict) and b.get("handlerCount") == 1 and b.get("manifestOk") is True and b.get("sideEffectMatch") is not False
        b01_checks.append((f"binding:{action}", ok,
                           f"handlerCount={b.get('handlerCount') if isinstance(b, dict) else None} manifestOk={b.get('manifestOk') if isinstance(b, dict) else None} sideEffectMatch={b.get('sideEffectMatch') if isinstance(b, dict) else None}"))
    _add(items, "B-01", "能力绑定唯一且一致", b01_checks,
         ctx.binding_paths + [f"spec/actions/{a}.json" for a in ctx.actions])

    b02_checks = [
        ("allManifestOk", all(isinstance(ctx.binding.get(a), dict) and ctx.binding[a].get("manifestOk") is True for a in ctx.actions),
         "存在未绑定或 manifestOk!=true 的动作"),
        ("noDuplicateHandlers", all(isinstance(ctx.binding.get(a), dict) and ctx.binding[a].get("handlerCount") == 1 for a in ctx.actions),
         "存在 handlerCount!=1"),
        ("noOrphanHandlers", not any(
            (ctx.task_evidence(t).get("e_binding.json", {}).get("data") or {}).get("orphans")
            for t in ctx.tasks
        ), "e_binding 报告存在 orphan handlers"),
    ]
    _add(items, "B-02", "Manifest 为唯一元数据源", b02_checks,
         ctx.binding_paths, note="静态绑定检查 manifestOk=true、handler 唯一；未执行运行时二次目录扫描（检查范围如实限定）")

    b03_checks = [
        ("validationEvidence", invalid_evidence or bool(reject_test_cases),
         f"schemaInvalidEvidence={invalid_evidence} rejectCases={len(reject_test_cases)}"),
        ("contractPassed", all(ctx.task_evidence(t).get("e_contract.json", {}).get("status") == "passed" for t in ctx.tasks),
         "e_contract 未全部 passed"),
    ]
    _add(items, "B-03", "入参/出参强校验", b03_checks,
         ["evidence/<TASK>/e_sec.json", "evidence/<TASK>/e_contract.json"],
         note="存在入参拒绝/护栏实测证据与输出 schema 定义；未逐动作断言 422 状态码（按规范如实限定）")

    b04_checks = []
    for task in ctx.tasks:
        te_text = ctx.all_evidence_text(include_raw=True, task=task)
        e_sec = ctx.task_evidence(task).get("e_sec.json", {})
        checks_map = {
            "unauthenticated": _has_any(te_text, [r"unauthenticated", r"未登录", r"unauthorized.*reject"]),
            "crossTenant": _has_any(te_text, [r"crossTenant", r"跨租户", r"tenant.*(isolation|隔离)"]),
            "permissionDenied": _has_any(te_text, [r"missingPermission", r"缺少权限", r"FORBIDDEN", r"D3_FORBIDDEN", r"无权"]),
            "dataScope": _has_any(te_text, [r"readUserScope", r"dataScope", r"本人", r"participant", r"非参与人"]),
            "http401or403": _has_any(te_text, [r"httpStatus\"?\s*:\s*(401|403)", r"\b401\b", r"\b403\b"]),
        }
        missing = [k for k, v in checks_map.items() if not v]
        b04_checks.append((f"task:{task}", e_sec.get("status") == "passed" and not missing,
                           f"e_sec.status={e_sec.get('status')} missing={missing}"))
    _add(items, "B-04", "身份/租户/权限/数据范围强制", b04_checks,
         ["evidence/<TASK>/e_sec.json"] + list(ctx.raw_files.keys()))

    b05_checks = []
    for task in ctx.tasks:
        suite_cases = [c for s in ctx.surefire_suites.values() for c in (s.get("cases") or [])]
        reject_cases = [c for c in suite_cases if re.search(r"reject|block|forbid|conflict|invalid|guard|without|non", c, re.I)]
        trace = ctx.task_evidence(task).get("e_trace.json", {}).get("data") or {}
        zero_write = trace.get("transactionRolledBack") is True or _has_any(ctx.all_evidence_text(True, task), [r"unauthorizedRowsWritten\"?\s*:\s*0", r"unauthorizedUpdates\"?\s*:\s*0"])
        b05_checks.append((f"task:{task}", bool(reject_cases) and zero_write,
                           f"rejectCases={len(reject_cases)} zeroWriteEvidence={zero_write}"))
    _add(items, "B-05", "前置条件与状态机", b05_checks,
         ["evidence/<TASK>/e_sec.json", "evidence/<TASK>/e_trace.json", "target/surefire-reports/"])

    conc_text = ctx.all_evidence_text(include_raw=True)
    conc_ok = _has_any(conc_text, [
        r"concurrentSameKey", r"concurrentIdempot", r"并发同\s*key", r"同\s*key\s*并发",
        r"concurrent.*same.?key", r"same.?key.*concurrent",
    ])
    b06_checks = [
        ("concurrentSameKeyEvidence", conc_ok,
         "仅顺序重放/单进程幂等证据；未见多线程同 request_key 并发仅执行一次证据"),
    ]
    for task in ctx.tasks:
        te_text = ctx.all_evidence_text(include_raw=True, task=task)
        conflict_code = _has_any(te_text, [r"ACTION_IDEMPOTENCY_CONFLICT"])
        conflict_http409 = _has_any(te_text, [
            r'"expectedHttpStatus"\s*:\s*409', r'"httpStatus"\s*:\s*409',
            r'"conflictHttpStatus"\s*:\s*409', r'HTTP\s*409', r'\bstatus\s*[:=]\s*409\b',
        ])
        b06_checks.append((f"task:{task}:sameKeyDifferentParamsConflict",
                           conflict_code and conflict_http409,
                           f"ACTION_IDEMPOTENCY_CONFLICT={conflict_code} http409Evidence={conflict_http409}"))
    _add(items, "B-06", "幂等重放/并发正确", b06_checks,
         ["evidence/<TASK>/e_trace.json", "evidence/<TASK>/e_sec.json"] + list(ctx.raw_files.keys()))

    dry_no_mutation = _has_any(ctx.all_evidence_text(True), [r"DRY_RUN", r"dryRun\"?\s*:\s*true", r"sideEffects\"?\s*:\s*false", r"idempotencyRecorded\"?\s*:\s*false"])
    dry_false_rejected = _has_any(ctx.all_evidence_text(True), [r"DRY_RUN_UNSUPPORTED", r"DRY_RUN_NOT_SUPPORTED", r"dry_run=false.*(拒绝|reject)", r"dryRun.*(拒绝|reject).*dry_run"])
    b07_checks = [
        ("dryRunZeroMutationEvidence", dry_no_mutation,
         "未见 dryRun=true 业务表零变更实测证据"),
        ("dryRunFalseRejected", dry_false_rejected,
         "未见 dry_run=false 动作调用 dryRun=true 被拒绝的测试/证据"),
    ]
    _add(items, "B-07", "dry-run 语义正确（COMMAND/DRAFT）", b07_checks,
         ["evidence/<TASK>/e_perf.json", "evidence/<TASK>/e_sec.json", "evidence/D3-RUNTIME/raw/D3-01-04-http-perf.json"])

    b08_checks = []
    l3_l4_actions = [a for a in ctx.actions if (ctx.manifests.get(a) or {}).get("risk") in ("L3", "L4")]
    drill_text = ctx.all_evidence_text(include_raw=True)
    drill_evidence = _has_any(drill_text, [r"compensationDrill", r"compensat.*(executed|passed|success)", r"补偿演练"])
    for action in l3_l4_actions:
        m = ctx.manifests.get(action) or {}
        comp = str(m.get("compensation") or "").strip()
        refs_action = bool(re.search(r"\b(?:[a-z][a-z0-9]*\.){2,}[a-z0-9-]+\b", comp) and any(tok in spec_actions for tok in re.findall(r"[a-z][a-z0-9]*(?:\.[a-z0-9-]+)+", comp)))
        refs_runbook = bool(re.search(r"runbook|补偿动作|registered action", comp, re.I))
        ok = bool(comp) and (refs_action or refs_runbook) and drill_evidence
        b08_checks.append((f"compensation:{action}", ok,
                           f"compensationLen={len(comp)} refsRegisteredAction={refs_action} refsRunbook={refs_runbook} drillEvidence={drill_evidence}"))
    if not l3_l4_actions:
        b08_checks.append(("noL3L4", True, "本功能无 L3/L4 动作"))
    _add(items, "B-08", "补偿可执行（L3/L4）", b08_checks,
         [f"spec/actions/{a}.json" for a in l3_l4_actions])

    fault_ok = _has_any(ctx.all_evidence_text(True), [
        r"faultInjection", r"fault_injection", r"故障注入", r"auditWriteFailure", r"outboxWriteFailure",
        r"businessWriteFailure", r"simulate.*(exception|failure)",
    ])
    b09_checks = [
        ("faultInjectionEvidence", fault_ok,
         "未见业务写后异常/审计写失败/Outbox 写失败故障注入证据（仅正常路径后 rollback 零残留）"),
    ]
    _add(items, "B-09", "事务/Outbox/审计一致", b09_checks,
         ["evidence/<TASK>/e_trace.json"] + list(ctx.raw_files.keys()))

    if mode == "full":
        bypass = _bypass(root)
        violations = bypass.get("violations") or []
        d3_violations = [v for v in violations if "D3" in str(v) or "d3" in str(v)]
        bypass_err = bypass.get("error")
    else:
        d3_violations = []
        bypass_err = None
        for t in ctx.tasks:
            drift = (ctx.summaries.get(t) or {}).get("externalGateDrift") or {}
            for v in drift.get("bypassViolations") or []:
                if "D3" in str(v) or "d3" in str(v):
                    d3_violations.append(v)
    controller_files = []
    api_roots = []
    for api in ((rec.get("classic_hci") or {}).get("apis") or []):
        parts = str(api).split()
        if parts:
            route = parts[-1]
            root_path = "/" + route.strip("/").split("/")[0] + ("/" + route.strip("/").split("/")[1] if len(route.strip("/").split("/")) > 1 else "")
            if root_path not in api_roots:
                api_roots.append(root_path)
    for ctrl in glob.glob(str(root / "**/src/main/java/**/*Controller.java"), recursive=True):
        text = _safe_text(Path(ctrl))
        if any(f'"{r}' in text for r in api_roots) or ("D3" in Path(ctrl).name and "GovernanceController" in Path(ctrl).name):
            controller_files.append(Path(ctrl))
    mapper_injected = [
        _rel(root, p) for p in controller_files
        if re.search(r"(private\s+final|@Autowired)[^;\n]*\bMapper\b", _safe_text(p))
    ]
    b10_checks = [
        ("d3BypassViolationsZero", not d3_violations and not bypass_err,
         f"errors={bypass_err} d3Violations={d3_violations[:3]} totalRepoViolations={len((_bypass(root).get('violations') or []) if mode == 'full' else [])}"),
        ("controllerNoMapperInjection", not mapper_injected,
         f"controllersChecked={len(controller_files)} mapperInjected={mapper_injected}"),
    ]
    _add(items, "B-10", "无旁路写入/无跨层违规", b10_checks,
         ["spec/security/bypass-scan.json"] + [_rel(root, p) for p in controller_files],
         note="D3 bypass violations=0；Controller 无 Mapper 注入；未运行 ArchUnit 全量（如实限定）")

    query_actions = [a for a in ctx.actions if (ctx.manifests.get(a) or {}).get("capability_type") in ("QUERY", "DRAFT")]
    if not query_actions:
        _add(items, "B-11", "查询可溯源与无数据语义", [], [], na_reason=f"本功能无 QUERY/DRAFT 动作（actions={ctx.actions}），B-11 适用条件不成立")
    else:
        b11_checks = []
        for action in query_actions:
            m = ctx.manifests.get(action) or {}
            out_path = root / str(m.get("output_schema") or "")
            out_txt = _safe_text(out_path)
            has_source_refs = '"sourceRefs"' in out_txt
            b11_checks.append((f"sourceRefs:{action}", has_source_refs,
                               f"output_schema={m.get('output_schema')} sourceRefs={'declared' if has_source_refs else 'missing'}"))
        _add(items, "B-11", "查询可溯源与无数据语义", b11_checks,
             [f"spec/schema/action/{a}.output.json" for a in query_actions],
             note="QUERY 输出 schema 已声明 sourceRefs 与 dataReady/notice 无数据语义（静态核对）")

    parity_action = PARITY_ACTION_BY_FEATURE.get(feature_id)
    dual_parity_ok, dual_parity_detail = _dual_channel_parity(root, parity_action)
    b12_checks = []
    for t in ctx.tasks:
        parity = ctx.task_evidence(t).get("e_parity.json", {}).get("data") or {}
        bp = parity.get("browserParity")
        b12_checks.append((f"task:{t}:browserParity", bp not in (None, "not-executed", "skipped"),
                           f"browserParity={bp} status={parity.get('status')}"))
        ev_dual = parity.get("dualChannelParity") if isinstance(parity.get("dualChannelParity"), dict) else None
        b12_checks.append((
            f"task:{t}:dualChannelParityEvidence",
            bool(ev_dual and ev_dual.get("verified") is True and ev_dual.get("action") == parity_action),
            f"e_parity.dualChannelParity="
            + (f"verified={ev_dual.get('verified')} action={ev_dual.get('action')}" if ev_dual else "missing"),
        ))
    b12_checks.append((
        "dualChannelParityRawTables",
        dual_parity_ok,
        f"action={parity_action} allParity={dual_parity_detail.get('allParity')} "
        f"entryParity={dual_parity_detail.get('parity')} tableEqual={dual_parity_detail.get('tableEqual')} "
        f"error={dual_parity_detail.get('error')}",
    ))
    _add(items, "B-12", "传统/Agent 双路径同源", b12_checks,
         ["evidence/<TASK>/e_parity.json", PARITY_RAW],
         note=(
             f"真库双渠道逐表 parity：代表动作 {parity_action} 同对象/同前态/同参数分别经 CLASSIC_REST 经典渠道与 "
             "AGENT 网关渠道真实 PG 执行，业务表/事件表/审计表三表 equal=true（D3-01-04-parity.json allParity=true）；"
             "其余动作未逐一做双渠道真库对比（见 e_parity.unverifiedScopes）"
         ))

    # B-13 N/A (no own scheduled/consumer)
    _add(items, "B-13", "系统任务/事件消费者也受治理", [], [],
         na_reason="流程域无自有定时任务/事件消费者（统一由平台 Outbox Relay 承担），B-13 适用条件不成立")

    b14_text = ctx.all_evidence_text(include_raw=True)
    code_present = _has_any(b14_text, [r"D3_[A-Z_]{3,}", r"ACTION_[A-Z_]{3,}", r"D3WF[A-Z_]*", r"ACTION_READ_DIRECT"])
    distinct_rejects = len(set(re.findall(r"Rejected\"?\s*:\s*\"([^\"，。:]{4,})", b14_text))) >= 2
    stack_leak = _has_any(b14_text, [r"java\.lang\.[A-Za-z]+Exception", r"SQLException", r"\\tat\\s+org\\."])
    b14_checks = [
        ("errorCodesPresent", code_present or distinct_rejects,
         f"codePatterns={code_present} distinctRejectMessages={distinct_rejects}"),
        ("noStackLeak", not stack_leak, "证据中出现异常堆栈/内部类名"),
    ]
    _add(items, "B-14", "错误码与异常映射正确", b14_checks,
         ["evidence/<TASK>/e_sec.json"] + list(ctx.raw_files.keys()))

    trace_text = ctx.all_evidence_text(include_raw=True)
    has_trace_id = _has_any(trace_text, [r'"traceId"\s*:', r'"trace_id"\s*:'])
    has_audit_id = _has_any(trace_text, [r'"auditId"\s*:', r'"audit_id"\s*:'])
    observed: set[str] = set()
    for t in ctx.tasks:
        tr = ctx.task_evidence(t).get("e_trace.json", {}).get("data") or {}
        observed.update(e for e in (tr.get("observedEvents") or []) if isinstance(e, str))
    declared_events = set(ctx.events)
    missing_events = sorted(declared_events - observed)
    ai_step_ok = True
    if "workflow.ai.step" in ctx.actions:
        ai_step_evidence = _has_any(trace_text, [r"workflow\.ai\.step"]) and _has_any(
            json.dumps(ctx.task_evidence("D3-01-04").get("e_trace.json", {}).get("data") or {}, ensure_ascii=False),
            [r"workflow\.ai\.step", r"AgentOsTask"],
        )
        ai_step_ok = ai_step_evidence
    # B-15 反双写：经网关的写 Action 不得出现同名重复事件或契约外多余事件
    dup_ok = True
    dup_details = []
    for t in ctx.tasks:
        for rel in ctx.raw_for_task(t):
            name = Path(rel).name
            data = _safe_json(root / rel) or {}
            if name.endswith("-gateway-remediation.json"):
                ex = data.get("execution") if isinstance(data.get("execution"), dict) else {}
                rows = ex.get("outboxRowsForTrace")
                types = ex.get("outboxEventTypes") if isinstance(ex.get("outboxEventTypes"), list) else []
                declared = data.get("declaredEvents") if isinstance(data.get("declaredEvents"), list) else []
                if rows != 1 or len(types) != 1 or (declared and types[0] != declared[0]):
                    dup_ok = False
                    dup_details.append(f"{name}:rows={rows},types={types},declared={declared}")
            elif name.endswith("-action-mesh-outbox.json"):
                ev = data.get("outboxEvents") if isinstance(data.get("outboxEvents"), list) else []
                if len(ev) != 1 or data.get("outboxRowsAfterReplay") != 1:
                    dup_ok = False
                    dup_details.append(f"{name}:events={len(ev)},afterReplay={data.get('outboxRowsAfterReplay')}")
            elif name.endswith("-ai-step-outbox.json"):
                if data.get("outboxRowsForRequestKey") not in (0, None) or data.get("extraOutboxEvents") not in (0, None):
                    dup_ok = False
                    dup_details.append(f"{name}:rows={data.get('outboxRowsForRequestKey')},extra={data.get('extraOutboxEvents')}")
    b15_checks = [
        ("returnsTraceId", has_trace_id, "证据未包含返回 traceId 字段"),
        ("returnsAuditId", has_audit_id, "证据未包含返回 auditId 字段"),
        ("allDeclaredEventsObserved", not missing_events, f"未在 observedEvents 中出现: {missing_events}"),
        ("workflowAiStepOutbox", ai_step_ok, "workflow.ai.step 未纳入 Outbox/实测证据"),
        ("noDuplicateOrExtraEvents", dup_ok, "; ".join(dup_details[:4])),
    ]
    _add(items, "B-15", "写入结果与副作用完整", b15_checks,
         ["evidence/<TASK>/e_trace.json"] + list(ctx.raw_files.keys()))

    # ---------------- C ----------------
    c_reason = (
        "ai_native.entry 仅 intent/page-copilot 不含 agent，且无 spec/agents manifest 引用本功能动作"
        "（N-10 not_applicable）；/workai/assistant/runs 与 SSE 属平台级 D1-06，本功能不适用"
    )
    agent_manifests_exists = any(
        (root / "spec/agents").is_dir() and any(f'"{a}"' in _safe_text(ap) for ap in (root / "spec/agents").glob("*.json"))
        for a in ctx.actions
    )
    if not agent_manifests_exists and "agent" not in entry:
        c_requirements = {
            "C-01": "运行接口符合契约", "C-02": "SSE 事件契约与顺序", "C-03": "Planner 计划严格 JSON 且校验",
            "C-04": "Agent 白名单/风险/预算强制", "C-05": "确认前/拒绝零写入", "C-06": "审批前零写入",
            "C-07": "审批通过执行一次且身份正确", "C-08": "L3/L4 审批合规", "C-09": "拒绝/取消/过期语义正确",
            "C-10": "确认/审批幂等与并发", "C-11": "模型失败与降级诚实", "C-12": "Agent Manifest 与评测",
        }
        for cid, req in c_requirements.items():
            detail_reason = c_reason
            if cid == "C-12":
                detail_reason = c_reason + "；Golden Set 4×200 评测 e_eval.json 另记 passed（不替代 Agent Manifest）"
            _add(items, cid, req, [], [], na_reason=detail_reason)
    else:
        # P2-3：不再硬编码 FAIL；按 C-01~C-12 逐项复算 e_run.json 原始观测 / surefire XML / manifest / e_agent_eval
        # 无证据或证据不满足即 FAIL（不改阈值、不放宽）。
        c_checks, c_evidence = _agent_runtime_c_checks(root, ctx, list(agent_manifests))
        for cid, req in C_REQUIREMENTS.items():
            _add(items, cid, req, c_checks.get(cid) or [
                ("agentRuntimeEvidence", False, "缺少 C 段核验项")], c_evidence)

    # ---------------- D ----------------
    d01_checks = []
    for t in ctx.tasks:
        tr = ctx.task_evidence(t).get("e_trace.json", {}).get("data") or {}
        counts_after = tr.get("countsAfterRollback") or {}
        zero = bool(counts_after) and all(v == 0 for v in counts_after.values())
        env = tr.get("envelope") or {}
        d01_checks.append((f"task:{t}", tr.get("status") == "passed" and tr.get("transactionRolledBack") is True and zero and env.get("complete") is True,
                           f"status={tr.get('status')} rolledBack={tr.get('transactionRolledBack')} countsAfterZero={zero} envelopeComplete={env.get('complete')}"))
    _add(items, "D-01", "Outbox 原子写入", d01_checks,
         ["evidence/<TASK>/e_trace.json"] + list(ctx.raw_files.keys()))

    _add(items, "D-02", "消费者幂等与重试", [], [],
         na_reason="流程域无事件消费者（平台级 D1-04-01 负责 Relay/消费者幂等），D-02 适用条件不成立")

    audit_ok = _has_any(ctx.all_evidence_text(True), [r"fe_ai_audit_log", r"audit_operation_log", r'"auditId"\s*:', r'"audit_id"\s*:'])
    audit_raw = _safe_json(root / "evidence/D3-RUNTIME/raw/D3-01-04-audit-trace.json") or {}
    audit_chain = audit_raw.get("chain") if isinstance(audit_raw, dict) and isinstance(audit_raw.get("chain"), dict) else {}
    audit_chain_view = audit_raw.get("chainView") if isinstance(audit_raw, dict) and isinstance(audit_raw.get("chainView"), dict) else {}
    chain_keys = [
        "feAiAuditLogHits", "outboxHits", "auditOperationLogHits", "actionInvocationHits",
        "runHits", "stepHits", "approvalHits",
    ]
    chain_ok = all(
        isinstance(audit_chain.get(k), (int, float)) and not isinstance(audit_chain.get(k), bool) and audit_chain.get(k) > 0
        for k in chain_keys
    )
    chain_view_keys = ["runs", "steps", "approvals", "actionInvocations", "outboxEvents", "feAiAuditLogs"]
    chain_view_ok = all(
        isinstance(audit_chain_view.get(k), (int, float)) and not isinstance(audit_chain_view.get(k), bool)
        and audit_chain_view.get(k) > 0
        for k in chain_view_keys
    )
    audit_fields_ok = (
        isinstance(audit_raw, dict)
        and isinstance(audit_raw.get("auditDetailSample"), dict)
        and not (audit_raw.get("requiredFieldsMissing") or [])
        and bool(audit_raw.get("traceId")) and bool(audit_raw.get("auditId"))
    )
    audit_controller_files = glob.glob(str(root / "**/src/main/java/**/AiNativeAuditController.java"), recursive=True)
    audit_endpoint_ok = any(
        '"/workai/admin/ai-native"' in _safe_text(Path(p)) and '"/audit/{traceId}"' in _safe_text(Path(p))
        for p in audit_controller_files
    )
    d03_checks = [
        ("auditFieldsComplete", audit_fields_ok,
         f"requiredFieldsMissing={audit_raw.get('requiredFieldsMissing') if isinstance(audit_raw, dict) else 'raw-missing'}"),
        ("traceIdChainAllPresent", chain_ok, f"chain={audit_chain}"),
        ("traceChainQueryAllPresent", chain_view_ok, f"chainView={audit_chain_view}"),
        ("auditEndpointAvailable", audit_endpoint_ok,
         f"controllers={[_rel(root, Path(p)) for p in audit_controller_files]}"),
        ("auditTableOrAuditIdEvidence", audit_ok,
         "任务证据未见 fe_ai_audit_log/audit_operation_log/auditId 写入及按 traceId 串联 run→step→action→approval→outbox 证据"),
    ]
    _add(items, "D-03", "审计字段完整可查", d03_checks,
         ["evidence/D3-RUNTIME/raw/D3-01-04-audit-trace.json", "evidence/<TASK>/e_trace.json"]
         + [_rel(root, Path(p)) for p in audit_controller_files]
         + list(ctx.raw_files.keys()))

    d04_checks = []
    secret_leak = _has_any(ctx.all_evidence_text(True), [
        r"Bearer\s+[A-Za-z0-9._-]{24,}", r'"password"\s*:\s*"[^"]+"', r'"secret"\s*:\s*"[^"]+"',
    ])
    for t in ctx.tasks:
        sec = ctx.task_evidence(t).get("e_sec.json", {})
        sec_data = sec.get("data") or {}
        iso = str(sec_data.get("tenantIsolation") or "")
        d04_checks.append((f"task:{t}", sec.get("status") == "passed" and bool(iso.strip()) and _has_any(json.dumps(sec_data, ensure_ascii=False), [r"tenant", r"租户"]),
                           f"e_sec.status={sec.get('status')} tenantIsolationLen={len(iso)}"))
    d04_checks.append(("noPlaintextSecret", not secret_leak, "证据中出现明文 Bearer token/password/secret"))
    _add(items, "D-04", "敏感数据保护", d04_checks,
         ["evidence/<TASK>/e_sec.json"] + list(ctx.raw_files.keys()))

    _add(items, "D-05", "提示注入/RAG 权限", [], [],
         na_reason="本域能力层不含模型调用/RAG（AI 入口复用平台运行时，另有平台验收），D-05 适用条件不成立")
    _add(items, "D-06", "密钥/模型供应商治理", [], [],
         na_reason="本域不配置模型供应商/API Key（平台职责），D-06 适用条件不成立")
    audit_controller_files = glob.glob(str(root / "**/src/main/java/**/AiNativeAuditController.java"), recursive=True)
    audit_controller_text = "\n".join(_safe_text(Path(p)) for p in audit_controller_files)
    audit_endpoint_decl = (
        '@RequestMapping("/workai/admin/ai-native")' in audit_controller_text
        and '@GetMapping("/audit/{traceId}")' in audit_controller_text
    )
    audit_permission_decl = 'system:config:list' in audit_controller_text and "@SaCheckPermission" in audit_controller_text
    audit_sec_path = root / "evidence/D3-RUNTIME/raw/D3-01-04-audit-security.json"
    audit_sec = _safe_json(audit_sec_path) or {}
    audit_401_ok = isinstance(audit_sec, dict) and audit_sec.get("unauthorizedHttpStatus") == 401
    audit_403_ok = (
        isinstance(audit_sec, dict)
        and audit_sec.get("forbiddenHttpStatus") == 403
        and audit_sec.get("forbiddenWithoutPermission") is True
    )
    audit_200_ok = isinstance(audit_sec, dict) and audit_sec.get("authorizedHttpStatus") == 200
    audit_mask_ok = (
        isinstance(audit_sec, dict)
        and audit_sec.get("maskedResponse") is True
        and audit_sec.get("sensitivePlaintextAbsent") is True
    )
    audit_test = _surefire_lookup(root, "AiNativeAuditControllerTest")
    audit_test_ok = bool(
        audit_test and audit_test["tests"] >= 3 and audit_test["failures"] == 0
        and audit_test["errors"] == 0 and audit_test["skipped"] == 0
    )
    audit_fresh = False
    if audit_sec_path.is_file() and ctx.latest_source.get("mtime"):
        audit_raw_mtime = audit_sec_path.stat().st_mtime
        audit_fresh = audit_raw_mtime >= ctx.latest_source["mtime"]
    d07_checks = [
        ("auditEndpointDeclared", audit_endpoint_decl,
         f"controllers={[_rel(root, Path(p)) for p in audit_controller_files]}"),
        ("auditEndpointPermissionAnnotation", audit_permission_decl,
         f"annotationSystemConfigList={audit_permission_decl}"),
        ("anonymousRejected401", audit_401_ok,
         f"unauthorizedHttpStatus={audit_sec.get('unauthorizedHttpStatus') if isinstance(audit_sec, dict) else 'raw-missing'}"),
        ("loggedInWithoutPermission403", audit_403_ok,
         f"forbiddenHttpStatus={audit_sec.get('forbiddenHttpStatus') if isinstance(audit_sec, dict) else 'raw-missing'} "
         f"forbiddenWithoutPermission={audit_sec.get('forbiddenWithoutPermission') if isinstance(audit_sec, dict) else None}"),
        ("authorizedCaller200", audit_200_ok,
         f"authorizedHttpStatus={audit_sec.get('authorizedHttpStatus') if isinstance(audit_sec, dict) else 'raw-missing'}"),
        ("responseMaskedNoPlaintext", audit_mask_ok,
         f"maskedResponse={audit_sec.get('maskedResponse') if isinstance(audit_sec, dict) else None} "
         f"sensitivePlaintextAbsent={audit_sec.get('sensitivePlaintextAbsent') if isinstance(audit_sec, dict) else None}"),
        ("auditSecurityTestClean", audit_test_ok, f"surefire={audit_test}"),
        ("auditSecurityEvidenceFresh", audit_fresh,
         f"raw mtime >= 最后代码改动 {ctx.latest_source.get('iso')} ({ctx.latest_source.get('file')})"),
    ]
    _add(items, "D-07", "管理/运维端点受保护", d07_checks,
         ["evidence/D3-RUNTIME/raw/D3-01-04-audit-security.json"]
         + [_rel(root, Path(p)) for p in audit_controller_files]
         + ["flowengine-modules/flowengine-system/src/test/java/org/flowengine/system/controller/system/AiNativeAuditControllerTest.java"],
         note="真实 Sa-Token SaInterceptor + MockMvc：未登录 401、已登录无权限 403、有权限 200 且敏感字段脱敏为 ***；D3AuditTrailService 对 detail/chain 做键名+JSON 递归脱敏")

    d08_checks = []
    adr_ok, adr_detail = _adr010_approved(root)
    for t in ctx.tasks:
        perf_entry = ctx.task_evidence(t).get("e_perf.json", {})
        perf = perf_entry.get("data") or {}
        perf_text = json.dumps(perf, ensure_ascii=False)
        has_scale = _has_any(perf_text, [r"dataset", r"seedRows", r"dataScale", r"tableTotalRows", r"rowsPerTable"])
        has_conc = bool(perf.get("concurrency") or perf.get("concurrencySmoke") or (isinstance(perf.get("concurrencySmoke"), dict) and perf["concurrencySmoke"].get("concurrency")))
        lat = perf.get("latencyMs") or (perf.get("concurrencySmoke") or {}).get("latencyMs") or {}
        has_lat = all(k in lat for k in ("p50", "p95", "p99", "max"))
        has_err = _has_any(perf_text, [r"errorRate", r"errorCount", r"successRate", r"success_rate", r"defect_5xx_or_timeout"])
        has_res = _has_any(perf_text, [r'"resource"', r'"cpu"', r'cpuPercent', r'workingSet', r'"jvm"', r'heap', r'"memory"'])
        slo = perf.get("slo") or {}
        budget_p95 = slo.get("p95_ms") if isinstance(slo, dict) else None
        budget_p99 = slo.get("p99_ms") if isinstance(slo, dict) else None
        if budget_p95 is None:
            budget_p95 = perf.get("budget_p95_ms")
        if budget_p99 is None:
            budget_p99 = perf.get("budget_p99_ms")
        p95 = lat.get("p95")
        p99 = lat.get("p99")
        slo_ok = True
        if budget_p95 is not None and p95 is not None:
            slo_ok = slo_ok and float(p95) <= float(budget_p95)
        if budget_p99 is not None and p99 is not None:
            slo_ok = slo_ok and float(p99) <= float(budget_p99)
        stale = bool(perf_entry.get("mtime") and ctx.latest_source.get("mtime") and perf_entry["mtime"] < ctx.latest_source["mtime"])
        missing = []
        if perf_entry.get("status") != "passed":
            missing.append(f"e_perf.status={perf_entry.get('status')}")
        if not has_scale:
            missing.append("dataScale")
        if not has_conc:
            missing.append("concurrency")
        if not has_lat:
            missing.append("latencyDistribution")
        if not has_err:
            missing.append("errorRate")
        if not has_res:
            missing.append("resourceUsage(cpu/memory/jvm)")
        if not slo_ok:
            missing.append("sloUnmet")
        if stale:
            missing.append(f"stale(e_perf < {ctx.latest_source.get('file')})")
        d08_checks.append((f"task:{t}:ePerfFields", not missing,
                           f"e_perf status={perf_entry.get('status')} missing={missing} p95={p95} p99={p99} slo={slo or perf.get('budget_p95_ms')}"))

        http_raw_rel = f"evidence/D3-RUNTIME/raw/{t}-http-perf.json"
        hp = _safe_json(root / http_raw_rel) or {}
        scenarios = hp.get("scenarios") if isinstance(hp.get("scenarios"), dict) else {}
        read_sc = scenarios.get("read") if isinstance(scenarios.get("read"), dict) else {}
        read_lat = read_sc.get("latencyMs") if isinstance(read_sc.get("latencyMs"), dict) else {}
        hp_p95 = read_lat.get("p95")
        hp_p99 = read_lat.get("p99")
        err_rate = read_sc.get("errorRate")
        hp_slo = hp.get("slo") if isinstance(hp.get("slo"), dict) else {}
        hp_slo_met = hp_slo.get("sloMet") is True
        read_slo_ok = (
            isinstance(hp_p95, (int, float)) and isinstance(hp_p99, (int, float))
            and float(hp_p95) <= 300.0 and float(hp_p99) <= 1000.0 and err_rate == 0
        )
        http_ok = (
            bool(hp) and hp.get("status") == "passed" and hp.get("executed") is True
            and hp_slo_met and read_slo_ok
        )
        d08_checks.append((f"task:{t}:httpPerfRawSlo", http_ok,
                           f"raw={http_raw_rel} status={hp.get('status')} executed={hp.get('executed')} "
                           f"sloMet={hp_slo_met} readP95={hp_p95} (<=300) readP99={hp_p99} (<=1000) errorRate={err_rate}"))

        conc = hp.get("concurrency")
        conc_ok = isinstance(conc, (int, float)) and not isinstance(conc, bool) and float(conc) >= 5000
        d08_checks.append((f"task:{t}:concurrency5000OrApprovedAdr", bool(conc_ok or adr_ok),
                           f"concurrency={conc} (<5000 不满足 §13.1)；{adr_detail}"))

        write_real = None
        for key, block in scenarios.items():
            if isinstance(block, dict) and str(key).lower().startswith("write") and block.get("dryRun") is False:
                write_real = key
        write_dry_values = [
            k for k, block in scenarios.items()
            if isinstance(block, dict) and str(k).lower().startswith("write") and block.get("dryRun") is True
        ]
        d08_checks.append((f"task:{t}:realWriteTransactionMeasured", bool(write_real),
                           f"realWriteScenario={write_real}; writeDryRunOnly={write_dry_values}（dryRun 写闸门零副作用，不等价真实写事务）"))
    _add(items, "D-08", "性能达标", d08_checks,
         [f"evidence/{t}/e_perf.json" for t in ctx.tasks]
         + [f"evidence/D3-RUNTIME/raw/{t}-http-perf.json" for t in ctx.tasks]
         + ["spec/adr/ADR-010-流程域性能口径与压测数据规模说明.md"],
         note="按 §13.1/§15.3 D-08 客观核对：读 SLO 与真实写事务（dryRun=false，唯一前缀清理）已实测达标；本地仅 4 并发未达 §13.1 要求的 5000 并发（k6 方案/脚本已交付，需可控压测环境），ADR-010 明确未申请豁免/未批准且 §2.2 允许豁免类型不含性能，故 D-08 因 5000 并发未证明如实 FAIL，不得以机器/数据量解释")

    alerts = _safe_json(root / "spec/observability/alerts.json")
    d09_checks = []
    for t in ctx.tasks:
        tr = ctx.task_evidence(t).get("e_trace.json", {}).get("data") or {}
        d09_checks.append((f"task:{t}", tr.get("status") == "passed" and (tr.get("envelope") or {}).get("complete") is True,
                           f"e_trace.status={tr.get('status')} envelopeComplete={(tr.get('envelope') or {}).get('complete')}"))
    d09_checks.append(("alertsConfig", isinstance(alerts, (dict, list)) and bool(alerts),
                       "spec/observability/alerts.json missing/empty"))
    _add(items, "D-09", "可观测与告警", d09_checks,
         ["evidence/<TASK>/e_trace.json", "spec/observability/alerts.json"],
         note="e_trace 通过且 Outbox envelope 完整、告警配置存在；未独立验证运行时 metrics/告警触发（如实限定）")

    _add(items, "D-10", "降级/超时/重试", [], [],
         na_reason="本域无模型/外部依赖超时降级链路（平台职责），D-10 适用条件不成立")

    jacoco = _jacoco(root)
    core_classes = list(D3_CORE_COVERAGE_CLASSES.get(feature_id, []))
    for shared_cls in D3_SHARED_MODIFIED_CORE_CLASSES:
        if shared_cls not in core_classes:
            core_classes.append(shared_cls)
    for action in ctx.actions:
        b = ctx.binding.get(action)
        if isinstance(b, dict) and b.get("handlerFile"):
            cls = Path(str(b["handlerFile"])).stem
            if cls not in core_classes:
                core_classes.append(cls)
    d11_checks = []
    for cls in core_classes:
        info = jacoco["classes"].get(cls)
        if not info:
            d11_checks.append((f"coverage:{cls}", False, "jacoco.csv 无该类覆盖率数据"))
            continue
        cov = info.get("lineCoverage")
        ok = cov is not None and cov >= 0.85
        d11_checks.append((f"coverage:{cls}", ok,
                           f"lineCoverage={cov} ({info.get('lineCovered')}/{info.get('lineTotal')}) csv={info.get('csv')}"))
    # 本轮修改的既有大文件：按 §13.1/§15.3「新增/修改核心代码行覆盖 ≥85%」以改动行口径校验，并披露整类覆盖率
    for cls, rel in D3_MODIFIED_LARGE_CLASSES.items():
        cl = _changed_line_coverage(root, rel, cls)
        info = jacoco["classes"].get(cls) or {}
        whole_cov = info.get("lineCoverage")
        whole_desc = (
            f"wholeClass={whole_cov} ({info.get('lineCovered')}/{info.get('lineTotal')})"
            if info else "wholeClass=jacoco.csv-missing"
        )
        if cl.get("error") is None and cl.get("addedLines") == 0:
            # 工作区与 HEAD 最近一次提交均无改动行：没有可校验的改动行，改动行口径不适用，
            # 如实披露整类覆盖率后跳过；一旦存在改动行仍按 ≥85% 严格判定。
            d11_checks.append((f"changedLineCoverage:{cls}", True,
                               f"noChangedLines(addedLines=0): 工作区与 HEAD 最近提交均无改动行，改动行口径不适用；"
                               f"{whole_desc}"))
            continue
        cov = cl.get("changedLineCoverage")
        ok = cl.get("error") is None and cov is not None and cov >= 0.85
        d11_checks.append((f"changedLineCoverage:{cls}", ok,
                           f"changedLineCoverage={cov} ({cl.get('coveredAdded')}/{cl.get('executableAdded')}) "
                           f"diffBase={cl.get('diffBase')} addedLines={cl.get('addedLines')} missed={cl.get('missed')} "
                           f"xml={cl.get('xml')} {whole_desc} error={cl.get('error')}"))
    # stale jacoco check
    stale_modules = []
    for csv_info in jacoco["csvFiles"]:
        ex = jacoco["execLatest"].get(csv_info["moduleDir"])
        if ex and ex["mtime"] > csv_info["mtime"]:
            stale_modules.append(f"{csv_info['file']} < {ex['file']}")
    for cls, rel in D3_MODIFIED_LARGE_CLASSES.items():
        cl = _changed_line_coverage(root, rel, cls)
        if cl.get("xmlMtime") and ctx.latest_source.get("mtime") and cl["xmlMtime"] < ctx.latest_source["mtime"]:
            stale_modules.append(
                f"{cl['xml']} ({_mtime_iso(cl['xmlMtime'])}) < 最后代码改动 {ctx.latest_source.get('iso')}"
            )
    skipped_tests = []
    for name, suite in ctx.surefire_suites.items():
        sf = _surefire_lookup(root, name)
        skipped = (sf or suite).get("skipped", 0) if (sf or isinstance(suite, dict)) else 0
        if skipped:
            skipped_tests.append(f"{name}:skipped={skipped}")
    d11_checks.append(("jacocoFresh", not stale_modules, "; ".join(stale_modules[:4])))
    d11_checks.append(("noSkippedCoreTests", not skipped_tests, f"skipped={skipped_tests}"))
    _add(items, "D-11", "测试覆盖与质量", d11_checks,
         ["flowengine-modules/flowengine-system/target/site/jacoco/jacoco.csv",
          "flowengine-workai-infrastructure/target/site/jacoco/jacoco.csv",
          "flowengine-server/target/site/jacoco/jacoco.csv",
          "flowengine-server/target/site/jacoco/jacoco.xml",
          "flowengine-workflow-api/target/site/jacoco/jacoco.csv",
          "flowengine-workflow-api/target/site/jacoco/jacoco.xml",
          "target/surefire-reports/"],
         note="新增核心类按整类行覆盖 ≥85%；本轮修改的既有大文件（OaActionGatewayImpl/ProcessInstanceController）按 §13.1/§15.3 字面「新增/修改核心代码行覆盖 ≥85%」以 git diff 改动行×jacoco.xml 校验（工作区无改动时回退 HEAD~1..HEAD 最近提交改动），并在 detail 披露整类行覆盖率")

    _add(items, "D-12", "演示隔离", [], [],
         na_reason="本域无 demo profile/真实写演示路径，D-12 适用条件不成立")

    # ---------------- E ----------------
    mock = _surefire_lookup(root, "D3ControllerMockMvcTest")
    e01_checks = [
        ("contractPassed", all(ctx.task_evidence(t).get("e_contract.json", {}).get("status") == "passed" for t in ctx.tasks),
         "e_contract 未全部 passed"),
        ("controllerMockMvc", bool(mock and mock["tests"] > 0 and mock["failures"] == 0 and mock["errors"] == 0),
         f"mockmvc={mock}"),
        ("classicApisDeclared", bool((rec.get("classic_hci") or {}).get("apis")), "classic_hci.apis 缺失"),
    ]
    _add(items, "E-01", "旧 REST 路径/字段兼容", e01_checks,
         ["evidence/<TASK>/e_contract.json", "flowengine-modules/flowengine-system/target/surefire-reports/TEST-org.flowengine.system.controller.D3ControllerMockMvcTest.xml"])

    e02_checks = [
        ("uiSchema", ui_ok and fb_ok, f"exists={ui_path.is_file()} featureId={(ui_data or {}).get('featureId')} fallbackOk={fb_ok}"),
        ("actionsResolvable", not dangling_ui_actions, f"dangling={dangling_ui_actions}"),
        ("uiLint", not [e for e in lint_errors if str(ctx.ui_rel) in e], "ui related lint errors"),
    ]
    _add(items, "E-02", "UI 投影契约（适用时）", e02_checks,
         [str(ctx.ui_rel)], note="ui schema/fallback 与绑定动作可解析；未做前端 blocks 真机断言（如实限定）")

    classic = rec.get("classic_hci") or {}
    if not classic.get("exports") and not _has_any(json.dumps(rec, ensure_ascii=False), [r"export"]):
        _add(items, "E-03", "分页/导出/脱敏兼容", [], [],
             na_reason="流程域无导出接口（classic_hci 未声明 exports 且无导出 Action），E-03 适用条件不成立")
    else:
        _add(items, "E-03", "分页/导出/脱敏兼容", [("exportsTested", False, "本工具未实现导出专项校验")],
             ["spec/features/registry.json"])

    e04_checks = [
        ("d3BypassZero", not d3_violations, f"d3Violations={d3_violations[:3]}"),
        ("legacyDebtNote", True, "ArchUnit 未在本工具执行；bypass_scan D3=0"),
    ]
    _add(items, "E-04", "Legacy 债务不增", e04_checks,
         ["spec/security/bypass-scan.json"],
         note="bypass_scan D3 违反=0；未执行 ArchUnit 全量（如实限定）")

    e05_checks = []
    for t in ctx.tasks:
        parity = ctx.task_evidence(t).get("e_parity.json", {}).get("data") or {}
        bp = parity.get("browserParity")
        e05_checks.append((f"task:{t}:browserParity", bp not in (None, "not-executed", "skipped"),
                           f"browserParity={bp}"))
        ev_dual = parity.get("dualChannelParity") if isinstance(parity.get("dualChannelParity"), dict) else None
        e05_checks.append((
            f"task:{t}:dualChannelParityEvidence",
            bool(ev_dual and ev_dual.get("verified") is True and ev_dual.get("action") == parity_action),
            f"e_parity.dualChannelParity="
            + (f"verified={ev_dual.get('verified')} action={ev_dual.get('action')}" if ev_dual else "missing"),
        ))
    e05_checks.append((
        "dualChannelParityRawTables",
        dual_parity_ok,
        f"action={parity_action} allParity={dual_parity_detail.get('allParity')} "
        f"tableEqual={dual_parity_detail.get('tableEqual')} error={dual_parity_detail.get('error')}",
    ))
    _add(items, "E-05", "双轨 UI/接口 Parity", e05_checks,
         ["evidence/<TASK>/e_parity.json", PARITY_RAW],
         note=(
             f"真机 Chrome(9527) 路由探测 + 真库双渠道逐表 parity（代表动作 {parity_action}：业务表/事件表/审计表 equal=true）；"
             "其余动作未逐一做双渠道真库对比"
         ))

    runtime_summary = _safe_json(root / "evidence/D3-RUNTIME/summary.json") or {}
    migrations_applied = (runtime_summary.get("realPostgres") or {}).get("allMigrationsApplied") is True
    mig_file, rb_file = FEATURE_MIGRATION.get(feature_id, ("", ""))
    mig_exists = bool(mig_file and (root / "script/ddl/postgresql/migrations" / mig_file).is_file())
    rb_exists = bool(rb_file and (root / "script/ddl/postgresql/rollbacks" / rb_file).is_file())
    changelog_text = _safe_text(root / CHANGELOG)
    changelog_has_feature = any(token in changelog_text for token in [feature_id] + ctx.tasks + ctx.actions[:3])
    changelog_has_rollback = "回滚" in changelog_text and (mig_file in changelog_text if mig_file else bool(mig_file))
    e06_checks = [
        ("migrationsAppliedInTestDb", migrations_applied,
         f"evidence/D3-RUNTIME/summary.json realPostgres.allMigrationsApplied={migrations_applied}"),
        ("migrationFile", mig_exists, f"script/ddl/postgresql/migrations/{mig_file}"),
        ("rollbackFile", rb_exists, f"script/ddl/postgresql/rollbacks/{rb_file}"),
        ("changelogUpdated", changelog_has_feature, f"CHANGELOG 未提及 {feature_id}/tasks/actions"),
        ("changelogRollbackNote", changelog_has_rollback, f"CHANGELOG 缺少含 {mig_file} 的回滚说明"),
    ]
    _add(items, "E-06", "文档与迁移/回滚", e06_checks,
         ["CHANGELOG.md", f"script/ddl/postgresql/migrations/{mig_file}",
          f"script/ddl/postgresql/rollbacks/{rb_file}", "evidence/D3-RUNTIME/summary.json"])

    # ---------------- F ----------------
    required_evidence = ["e_binding.json", "e_contract.json", "e_sec.json", "e_trace.json", "e_perf.json", "e_parity.json", "e_eval.json", "e_unit.json", "e_verify.json", "e_lint.json"]
    f01_checks = []
    for t in ctx.tasks:
        files = ctx.task_evidence(t)
        summary = ctx.summaries.get(t) or {}
        missing_req = [n for n in required_evidence if n not in files]
        not_passed = [n for n in required_evidence if n in files and files[n].get("status") != "passed"]
        f01_checks.append((f"task:{t}:summary", summary.get("status") == "passed", f"summary.status={summary.get('status')}"))
        f01_checks.append((f"task:{t}:evidence", not missing_req and not not_passed,
                           f"missing={missing_req} notPassed={not_passed}"))
        ctx_fields = {
            "commit": summary.get("commit"),
            "verifiedAt": summary.get("verifiedAt"),
            "branch": summary.get("branch"),
            "module": summary.get("module"),
        }
        missing_ctx = [k for k, v in ctx_fields.items() if not v]
        f01_checks.append((f"task:{t}:summaryFields", not missing_ctx,
                           f"summary 缺字段 {missing_ctx}（规范 §15.2 要求 命令/时间/commit/分支/module）"))
        stale_files = []
        if ctx.latest_source.get("mtime"):
            for name, entry in files.items():
                if entry.get("mtime") and entry["mtime"] < ctx.latest_source["mtime"]:
                    stale_files.append(f"{name}({_mtime_iso(entry['mtime'])})")
        f01_checks.append((f"task:{t}:freshness", not stale_files,
                           f"旧于最后代码改动 {ctx.latest_source.get('iso')} ({ctx.latest_source.get('file')}): {stale_files}"))
        tests_log = root / "evidence" / t / "e_tests.log"
        tests_log_ok = tests_log.is_file() and tests_log.stat().st_size > 0
        tests_log_fresh = bool(
            tests_log_ok and ctx.latest_source.get("mtime")
            and tests_log.stat().st_mtime >= ctx.latest_source["mtime"]
        )
        f01_checks.append((f"task:{t}:testsLog", tests_log_ok and tests_log_fresh,
                           f"evidence/{t}/e_tests.log exists={tests_log.is_file()} "
                           f"size={tests_log.stat().st_size if tests_log.is_file() else 0} "
                           f"mtime={_mtime_iso(tests_log.stat().st_mtime) if tests_log.is_file() else None} "
                           f">= latestSource={ctx.latest_source.get('iso')}"))
        real_runtime_ev = []
        for ename in ("e_contract", "e_parity", "e_sec", "e_trace", "e_perf"):
            edata = (files.get(ename) or {}).get("data")
            if isinstance(edata, dict) and edata.get("executionKind") == "real-runtime-evidence" and edata.get("runtimeVerified") is True:
                real_runtime_ev.append(ename)
        method_text = str(summary.get("method") or "")
        method_ok = bool(method_text) and (
            not real_runtime_ev or (("真实" in method_text) and ("仅静态核对" not in method_text))
        )
        f01_checks.append((f"task:{t}:methodTruthful", method_ok,
                           f"summary.method={method_text[:160]!r} realRuntimeEvidence={real_runtime_ev}"))
        gate_status = summary.get("gateStatus")
        if isinstance(gate_status, dict):
            mismatch = {
                k: v for k, v in gate_status.items()
                if (rec.get("gates") or {}).get(k, {}).get("status") not in (None, v)
            }
            f01_checks.append((f"task:{t}:gateStatusConsistency", not mismatch,
                               f"summary.gateStatus 与 registry 不一致: {mismatch}"))
    runtime_summary_path = root / "evidence/D3-RUNTIME/summary.json"
    if runtime_summary_path.is_file() and ctx.latest_source.get("mtime"):
        rs_mtime = runtime_summary_path.stat().st_mtime
        f01_checks.append((("runtimeSummaryFreshness"), rs_mtime >= ctx.latest_source["mtime"],
                           f"evidence/D3-RUNTIME/summary.json mtime={_mtime_iso(rs_mtime)} < 最后代码改动 {ctx.latest_source.get('iso')}"))
    _add(items, "F-01", "证据齐全且新鲜", f01_checks,
         [f"evidence/{t}/summary.json" for t in ctx.tasks]
         + [f"evidence/{t}/e_lint.json" for t in ctx.tasks]
         + [f"evidence/{t}/e_tests.log" for t in ctx.tasks]
         + ["evidence/D3-RUNTIME/summary.json"])

    f02_checks = []
    for t in ctx.tasks:
        ev = ctx.task_evidence(t).get("e_verify.json", {}).get("data") or {}
        summary = ctx.summaries.get(t) or {}
        checks_ok = all(c.get("ok") is True for c in (summary.get("checks") or []) if isinstance(c, dict))
        f02_checks.append((f"task:{t}", ev.get("status") == "passed" and summary.get("status") == "passed" and checks_ok,
                           f"e_verify={ev.get('status')} summary={summary.get('status')} checksOk={checks_ok}"))
    _add(items, "F-02", "`make verify` 通过", f02_checks,
         [f"evidence/{t}/e_verify.json" for t in ctx.tasks] + [f"evidence/{t}/summary.json" for t in ctx.tasks])

    open_rems = _open_remediations(root, feature_id)
    p0_p1_open = len(open_rems)
    acceptance_text = _safe_text(root / ACCEPTANCE_REPORT)
    independent_ok = bool(acceptance_text) and ("验收人" in acceptance_text)
    f04_checks = [
        ("independentAcceptanceReport", independent_ok, "独立验收报告不存在或无验收人信息"),
        ("openRemediations", p0_p1_open == 0,
         "OPEN 整改单: " + "; ".join(f"{r['file']}({r['clauses']})" for r in open_rems)),
    ]
    _add(items, "F-04", "独立验收与整改关闭", f04_checks,
         [ACCEPTANCE_REPORT] + [r["file"] for r in open_rems])

    head = run_git(["rev-parse", "HEAD"], root)
    recorded_commits = {t: (ctx.summaries.get(t) or {}).get("commit") for t in ctx.tasks}
    f05_checks = [
        ("headMatchesSummaryCommit", bool(head) and all(c == head for c in recorded_commits.values() if c),
         f"HEAD={head[:12] if head else None} summaryCommits={ {k: (v or '')[:12] for k, v in recorded_commits.items()} }"),
        ("acceptanceReportF05", bool(re.search(r"\|\s*F-05\s*\|\s*PASS\s*\|", acceptance_text)),
         "验收报告未记录 F-05 PASS 声明"),
    ]
    _add(items, "F-05", "变更纪律", f05_checks,
         ["git HEAD", "evidence/<TASK>/summary.json", ACCEPTANCE_REPORT],
         note="HEAD 与 summary 记录一致（未 commit/未推）；F-05 过程纪律依据验收报告记录核对")

    gates_ok = all(
        (v or {}).get("status") in ("passed", "not_applicable", "waived")
        for v in (rec.get("gates") or {}).values()
    )
    f06_checks = [
        ("featureStatusDone", rec.get("status") == "done", f"status={rec.get('status')}"),
        ("allGatesResolved", gates_ok, "存在 pending/failed gates"),
        ("changelogUpdated", changelog_has_feature, f"CHANGELOG 未包含 {feature_id} 变更"),
        ("acceptanceReportNonEmpty", len(acceptance_text.strip()) > 200, "验收报告为空/过短"),
    ]
    _add(items, "F-06", "文档与契约同步", f06_checks,
         ["CHANGELOG.md", "spec/features/registry.json", ACCEPTANCE_REPORT],
         note="CHANGELOG/FeatureRecord/验收报告已同步；未关闭整改台账仍见 F-04")

    matrix = _safe_json(root / COVERAGE_MATRIX)
    f07_checks = [("coverageMatrixExists", isinstance(matrix, dict), COVERAGE_MATRIX)]
    if isinstance(matrix, dict):
        feat_entry = next((f for f in (matrix.get("features") or []) if isinstance(f, dict) and f.get("featureId") == feature_id), None)
        matrix_actions = [a.get("action") for a in ((feat_entry or {}).get("actions") or []) if isinstance(a, dict)]
        missing_matrix_actions = sorted(set(ctx.actions) - set(matrix_actions))
        all_bound = all(
            isinstance(a.get("handler"), dict) and a["handler"].get("handlerCount") == 1
            for a in ((feat_entry or {}).get("actions") or []) if isinstance(a, dict)
        ) if feat_entry else False
        f07_checks.extend([
            ("featureEntry", feat_entry is not None, f"coverage-matrix 缺少 {feature_id}"),
            ("allActionsListed", not missing_matrix_actions, f"matrix 缺少 actions={missing_matrix_actions}"),
            ("allActionsBound", all_bound, "matrix 中存在未唯一绑定 handler 的 Action"),
            ("unimplementedListPresent", isinstance(matrix.get("unimplementedOrUncovered"), list) and len(matrix.get("unimplementedOrUncovered") or []) > 0,
             "未实现/未覆盖清单缺失或为空"),
            ("generatedAt", bool(matrix.get("generatedAt")), "缺少 generatedAt"),
        ])
    _add(items, "F-07", "覆盖矩阵精确", f07_checks,
         [COVERAGE_MATRIX, "spec/features/registry.json", "evidence/<TASK>/e_binding.json"],
         note="覆盖矩阵已生成并列出未实现/未覆盖项；未实现/未覆盖项不宣称达标")

    # F-08 final conclusion in report
    conclusion_match = re.search(r"结论\s*[:：]\s*\*{0,2}\s*(ACCEPT|REJECT)", acceptance_text)
    conclusion = conclusion_match.group(1) if conclusion_match else None
    conditional = _has_positive_conditional_pass(acceptance_text)
    f08_checks = [
        ("reportConclusion", conclusion in ("ACCEPT", "REJECT"), f"conclusion={conclusion}"),
        ("noConditionalPass", not conditional, "报告出现“有条件通过”"),
    ]
    _add(items, "F-08", "验收报告最终结论", f08_checks,
         [ACCEPTANCE_REPORT])

    # F-03 computed from all other items (self-consistent, not hardcoded).
    other_fails = [i for i in items if i["status"] == "FAIL"]
    fail_count_before = len(other_fails)
    f03_ok = fail_count_before == 0 and p0_p1_open == 0
    _add(items, "F-03", "`backend_acceptance` 通过", [
        ("resultPASSWithoutOpenFail", fail_count_before == 0, f"当前 A-F 其他项 FAIL={fail_count_before}"),
        ("p0_p1_open_zero", p0_p1_open == 0, f"未关闭 P0/P1 整改单={p0_p1_open}"),
    ], [f"evidence/{feature_id}/backend_acceptance.json"],
         note="F-03 由本次工具按其余 A-F 项与未关闭 P0/P1 实时推导（非写死）；存在其他 FAIL 时 F-03 必为 FAIL")

    # sort items into §15.3 order with F-03 placed at its natural index
    order = [
        *[f"A-{i:02d}" for i in range(1, 13)],
        *[f"B-{i:02d}" for i in range(1, 16)],
        *[f"C-{i:02d}" for i in range(1, 13)],
        *[f"D-{i:02d}" for i in range(1, 13)],
        *[f"E-{i:02d}" for i in range(1, 7)],
        *[f"F-{i:02d}" for i in range(1, 9)],
    ]
    order_index = {k: idx for idx, k in enumerate(order)}
    items.sort(key=lambda x: order_index.get(x["id"], 999))
    fail_count = sum(1 for i in items if i["status"] == "FAIL")
    sections: dict[str, Any] = {}
    for sec in ("A", "B", "C", "D", "E", "F"):
        sec_items = [i for i in items if i["section"] == sec]
        sections[sec] = {
            "total": len(sec_items),
            "pass": sum(1 for i in sec_items if i["status"] == "PASS"),
            "fail": sum(1 for i in sec_items if i["status"] == "FAIL"),
            "na": sum(1 for i in sec_items if i["status"] == "N/A"),
        }
    result = "PASS" if (fail_count == 0 and p0_p1_open == 0) else "FAIL"
    return {
        "schemaVersion": "1.0",
        "featureId": feature_id,
        "domain": rec.get("domain"),
        "name": rec.get("name"),
        "priority": rec.get("priority"),
        "riskTier": rec.get("risk_tier"),
        "tasks": ctx.tasks,
        "generatedAt": _now(),
        "tool": "scripts/ai-native/backend_acceptance.py",
        "mode": mode,
        "result": result,
        "fail_count": fail_count,
        "p0_p1_open": p0_p1_open,
        "counts": {
            "total": len(items),
            "pass": sum(1 for i in items if i["status"] == "PASS"),
            "fail": fail_count,
            "na": sum(1 for i in items if i["status"] == "N/A"),
        },
        "sections": sections,
        "fail_items": [i["id"] for i in items if i["status"] == "FAIL"],
        "openRemediations": [
            {"file": r["file"], "clauses": r["clauses"], "conclusion": r["conclusion"]}
            for r in open_rems
        ],
        "freshness": {
            "latestWorkflowSourceChange": ctx.latest_source.get("iso"),
            "latestWorkflowSourceFile": ctx.latest_source.get("file"),
        },
        "items": items,
        "method": (
            "只读扫描 registry/spec 契约/evidence/<TASK> 证据与 raw/surefire/JaCoCo/整改单/CHANGELOG/coverage-matrix；"
            "按 §15.3 A-F 客观标准逐项计算，未满足 MUST 判 FAIL，N/A 仅用于适用条件不成立并写明理由；"
            "F-03 由本次其余项与未关闭 P0/P1 实时推导"
        ),
    }


def _has_positive_conditional_pass(text: str) -> bool:
    """报告把结论写成"有条件通过"时才返回 True；"无/不得写成'有条件通过'"等否定表述不算。"""
    negations = ("无", "不", "未", "非", "禁", "勿", "没")
    for m in re.finditer(r"有条件通过", text):
        prefix = text[max(0, m.start() - 12):m.start()]
        if any(n in prefix for n in negations):
            continue
        return True
    return False


def resolve_features(root: Path, registry: list[dict[str, Any]], args: argparse.Namespace) -> list[str]:
    if args.feature:
        return list(dict.fromkeys(args.feature))
    if args.domain:
        return [r["feature_id"] for r in registry if r.get("domain") == args.domain]
    if args.task:
        return [r["feature_id"] for r in registry if args.task in (r.get("tasks") or [])]
    return DEFAULT_FEATURES


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="后端 AI 原生 4.0 独立验收（§15.3 A-F / F-03）")
    parser.add_argument("--feature", action="append", default=None, help="Feature ID（可重复）")
    parser.add_argument("--domain", default=None, help="按域评估 registry 中该域全部 Feature")
    parser.add_argument("--task", default=None, help="按任务 ID 解析所属 Feature")
    parser.add_argument("--mode", choices=["full", "fast"], default="full",
                        help="full=运行 spec_lint + bypass_scan；fast=复用证据内门禁摘要（跳过重型扫描）")
    parser.add_argument("--root", default=None, help="仓库根目录（默认自动推断）")
    args = parser.parse_args(argv)

    root = Path(args.root).resolve() if args.root else repo_root()
    registry = _safe_json(root / "spec/features/registry.json")
    if not isinstance(registry, list) or not registry:
        print("[backend_acceptance] error: spec/features/registry.json missing/invalid", file=sys.stderr)
        return 2
    feature_ids = resolve_features(root, registry, args)
    if not feature_ids:
        print("[backend_acceptance] error: no feature selected/matched", file=sys.stderr)
        return 2
    all_pass = True
    for fid in feature_ids:
        result = evaluate_feature(root, fid, registry, args.mode)
        out_path = root / "evidence" / fid / "backend_acceptance.json"
        out_path.parent.mkdir(parents=True, exist_ok=True)
        out_path.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")
        print(
            "[backend_acceptance] feature=%s result=%s fail_count=%s p0_p1_open=%s pass/fail/na=%s/%s/%s fails=%s output=%s"
            % (
                fid,
                result.get("result"),
                result.get("fail_count"),
                result.get("p0_p1_open"),
                (result.get("counts") or {}).get("pass"),
                (result.get("counts") or {}).get("fail"),
                (result.get("counts") or {}).get("na"),
                ",".join(result.get("fail_items") or []) or "-",
                _rel(root, out_path),
            )
        )
        if result.get("result") != "PASS":
            all_pass = False
    return 0 if all_pass else 1


if __name__ == "__main__":
    raise SystemExit(main())
