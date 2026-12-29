# -*- coding: utf-8 -*-
"""STUDIO-AI-23 视觉保真度评测与迭代门禁（E-EVAL 视觉部分）。

做什么：
  1) 复用 STUDIO-AI-24 视觉参考样本集（spec/studio/visual-samples/index.json + fixtures.json + assets/*.png）
     与保真阈值（spec/studio/vision-protocol/v1.json#fidelity.thresholds）。
  2) 汇入两类真实视觉评测产物（真实 Playwright 草稿渲染 + 真实 VLM/视觉管线产生的 UI Document 与截图）：
       - prototype/chart：evidence/P2-ACCEPTANCE/ai21-regression/eval-results-p2r.json（AI-21 P2 回归）
       - url：evidence/STUDIO-AI-22/r3/eval-results-r3.json（AI-22 R3 官方）
  3) 独立像素级复算（不调用文本模型、不把文本模型当视觉）：对每个样本的参考图 PNG 与生成页渲染 PNG
     重新计算灰度 SSIM（8×8 窗口，C1/C2，口径与 VisionImageMetrics.java 一致）、像素差比例（|Δluma|>24）、
     平均亮度差，并与 runner 报告值逐样本比对（容差校验存档渲染图可复现性）。
  4) 按样本类型聚合（prototype 12 / chart 4 / url 10），逐阈值判定；阈值与 plan §3.1.1 数值一致，
     脚本内置 PLAN_THRESHOLDS 作为“不得下调”锚点（vision-protocol 阈值低于锚点即报错）。
  5) 产出 evidence/STUDIO-AI-23/：e_eval.json、samples-results.json（逐样本）、failure-samples.json
     （失败样本归档与回归集）、baseline.json（回归基线）、REPORT.md、reports/eval.md、
     manual-review-form.md（人工评分表，NOT_MEASURED）。
  6) --verify：CI 确定性门禁（不调用模型/浏览器/网络）：核对样本集与源结果 sha256、阈值未被下调、
     从 samples-results 复算聚合/阈值检查/§3.1.1/残留集并与 e_eval 对照、与 baseline 一致、
     残留集不得出现已接受基线之外的新失败；若环境有 numpy/Pillow 则同时重算像素指标核对。
     缺 numpy/Pillow 时仅跳过像素重算并在输出中明确标注。

用法：
  py -3 scripts/ai-native/eval_studio_ai23.py --live
  py -3 scripts/ai-native/eval_studio_ai23.py --verify
"""
from __future__ import annotations

import argparse
import hashlib
import io
import json
import os
import struct
import sys
import time
from datetime import datetime
from pathlib import Path
from typing import Any

SCRIPT_VERSION = "v1"
TASK = "STUDIO-AI-23"
SCHEMA_VERSION = "studio.ai.fidelity-eval/v1"
OUT_REL = "evidence/STUDIO-AI-23"
INDEX_REL = "spec/studio/visual-samples/index.json"
FIXTURES_REL = "spec/studio/visual-samples/fixtures.json"
PROTOCOL_REL = "spec/studio/vision-protocol/v1.json"
SCRIPT_REL = "scripts/ai-native/eval_studio_ai23.py"

# plan §3.1.1 / vision-protocol fidelity.thresholds 的锚点（只允许持平或更严，不允许下调）
PLAN_THRESHOLDS: dict[str, dict[str, float]] = {
    "prototype": {"componentMappingCoverage": 0.85, "textAccuracy": 0.95, "chartRecognition": 0.90,
                  "blockStructureConsistency": 0.90, "ssim": 0.80, "diffConvergence": 0.85},
    "chart": {"componentMappingCoverage": 0.85, "textAccuracy": 0.95, "chartRecognition": 0.90,
              "blockStructureConsistency": 0.90, "ssim": 0.80, "diffConvergence": 0.85},
    "url": {"componentMappingCoverage": 0.90, "textAccuracy": 0.98, "chartRecognition": 0.90,
            "blockStructureConsistency": 0.92, "ssim": 0.85, "diffConvergence": 0.90},
}
METRIC_KEYS = ["componentMappingCoverage", "textAccuracy", "chartRecognition",
               "blockStructureConsistency", "ssim", "diffConvergence"]
KINDS = ["prototype", "chart", "url"]

# 计划 §3.1.1 两套输入形态口径（图片/截图 与 URL）；人工验收与预览/应用/回滚另列
SECTION311: dict[str, dict[str, Any]] = {
    "imageInputs": {
        "kinds": ["prototype", "chart"],
        "thresholds": {"componentMappingCoverage": 0.85, "textAccuracy": 0.95, "chartRecognition": 0.90,
                       "blockStructureConsistency": 0.90, "ssim": 0.80, "diffConvergence": 0.85},
    },
    "urlInputs": {
        "kinds": ["url"],
        "thresholds": {"componentMappingCoverage": 0.90, "textAccuracy": 0.98, "chartRecognition": 0.90,
                       "blockStructureConsistency": 0.92, "ssim": 0.85, "interactiveElementMapping": 0.90},
    },
}

SOURCES: list[dict[str, Any]] = [
    {
        "name": "ai21-p2-regression",
        "kinds": ["prototype", "chart"],
        "results": "evidence/P2-ACCEPTANCE/ai21-regression/eval-results-p2r.json",
        "artifactBase": "evidence/P2-ACCEPTANCE/ai21-regression",
        "rows": 16,
    },
    {
        "name": "ai22-r3",
        "kinds": ["url"],
        "results": "evidence/STUDIO-AI-22/r3/eval-results-r3.json",
        "artifactBase": "evidence/STUDIO-AI-22",
        "rows": 10,
    },
]

# 存档渲染 PNG 独立复算与 runner 报告值的容差（匹配样本实测误差 ≤1e-4；报告值四舍五入到 4 位）
ARTIFACT_TOL = {"ssim": 0.002, "pixelDiffRatio": 0.002, "meanAbsLumaDiff": 0.05}

# 在 2026-12-28 首次基线评测中已如实登记并向上移交的残留（新增失败不在本集合内 → verify 失败）
ACCEPTED_RESIDUAL_IDS = {
    "prototype.diffConvergence",
    "chart.blockStructureConsistency",
    "url.diffConvergence",
    "artifact:url.ssimRecomputed",
    "artifact_mismatch:url-mdn-form-reference",
    "artifact_mismatch:url-mui-text-field",
    "manual_acceptance",
    "per_sample_below_threshold",
}

REFERENCE_EVIDENCE = {
    "previewApplyRollback": {
        "status": "REFERENCED",
        "note": "§3.1.1「生成页可预览/可应用/可回滚」由 P3 真实浏览器 E2E 与 FE-09 证据覆盖，本执行器不重复执行。",
        "evidence": [
            "evidence/P3-ACCEPTANCE/summary.json",
            "ddsoft-oa-web:docs/ai-native/evidence/STUDIO-FE-09/summary.json",
        ],
    }
}

VOLATILE_TOP_KEYS = {"generatedAt", "evaluatedAt", "repro"}


class EvalError(RuntimeError):
    pass


def repo_root() -> Path:
    return Path(__file__).resolve().parents[2]


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def load_json(path: Path) -> Any:
    with path.open("r", encoding="utf-8-sig") as fh:
        return json.load(fh)


def dump_json(path: Path, data: Any) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with io.open(str(path), "w", encoding="utf-8", newline="\n") as fh:
        json.dump(data, fh, ensure_ascii=False, indent=2)
        fh.write("\n")


def write_text(path: Path, text: str) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with io.open(str(path), "w", encoding="utf-8", newline="\n") as fh:
        fh.write(text)


def now_iso() -> str:
    return datetime.now().astimezone().isoformat(timespec="seconds")


def png_dimensions(path: Path) -> tuple[int, int]:
    with path.open("rb") as fh:
        head = fh.read(24)
    if len(head) < 24 or head[:8] != b"\x89PNG\r\n\x1a\n" or head[12:16] != b"IHDR":
        raise EvalError("不是有效 PNG：%s" % path)
    width, height = struct.unpack(">II", head[16:24])
    return int(width), int(height)


def pixel_deps():
    try:
        import numpy as np  # type: ignore
        from PIL import Image  # type: ignore
        return np, Image
    except Exception:
        return None, None


def dep_versions() -> dict[str, Any]:
    np, Image = pixel_deps()
    return {
        "numpy": getattr(np, "__version__", None) if np is not None else None,
        "pillow": getattr(Image, "__version__", None) if Image is not None else None,
    }


def recompute_image_metrics(ref_path: Path, act_path: Path) -> dict[str, Any]:
    """独立像素级复算：与 VisionImageMetrics.java 一致的灰度 SSIM / 像素差比例 / 平均亮度差。"""
    np, Image = pixel_deps()
    if np is None or Image is None:
        raise EvalError("numpy/Pillow 不可用，无法执行像素级复算")

    def luma(p: Path):
        with Image.open(str(p)) as im:
            rgb = np.asarray(im.convert("RGB"), dtype="float64")
        return 0.299 * rgb[:, :, 0] + 0.587 * rgb[:, :, 1] + 0.114 * rgb[:, :, 2]

    ref = luma(ref_path)
    act = luma(act_path)
    scaled = ref.shape != act.shape
    if scaled:
        with Image.open(str(act_path)) as im:
            resized = im.convert("RGB").resize((ref.shape[1], ref.shape[0]), Image.BILINEAR)
            rgb = np.asarray(resized, dtype="float64")
        act = 0.299 * rgb[:, :, 0] + 0.587 * rgb[:, :, 1] + 0.114 * rgb[:, :, 2]
    diff = np.abs(ref - act)
    pixel_diff_ratio = float((diff > 24.0).mean())
    mean_abs = float(diff.mean())
    height, width = ref.shape
    hb, wb = height // 8, width // 8
    a = ref[: hb * 8, : wb * 8].reshape(hb, 8, wb, 8).transpose(0, 2, 1, 3).reshape(hb * wb, 64)
    b = act[: hb * 8, : wb * 8].reshape(hb, 8, wb, 8).transpose(0, 2, 1, 3).reshape(hb * wb, 64)
    mean_a = a.mean(axis=1)
    mean_b = b.mean(axis=1)
    var_a = ((a - mean_a[:, None]) ** 2).mean(axis=1)
    var_b = ((b - mean_b[:, None]) ** 2).mean(axis=1)
    cov = ((a - mean_a[:, None]) * (b - mean_b[:, None])).mean(axis=1)
    c1 = (0.01 * 255.0) ** 2
    c2 = (0.03 * 255.0) ** 2
    ssim = ((2 * mean_a * mean_b + c1) * (2 * cov + c2)) / (
        (mean_a * mean_a + mean_b * mean_b + c1) * (var_a + var_b + c2)
    )
    ssim_mean = float(np.clip(ssim.mean(), -1.0, 1.0))
    return {
        "ssim": round(ssim_mean, 6),
        "pixelDiffRatio": round(pixel_diff_ratio, 6),
        "meanAbsLumaDiff": round(mean_abs, 4),
        "width": int(width),
        "height": int(height),
        "scaled": bool(scaled),
    }


# ---------------------------------------------------------------------------
# 静态校验：样本集 / 夹具 / 阈值
# ---------------------------------------------------------------------------

def validate_suite(root: Path) -> dict[str, Any]:
    index_path = root / INDEX_REL
    fixtures_path = root / FIXTURES_REL
    protocol_path = root / PROTOCOL_REL
    for p in (index_path, fixtures_path, protocol_path):
        if not p.exists():
            raise EvalError("缺少输入文件：%s" % p)
    index = load_json(index_path)
    fixtures = load_json(fixtures_path)
    protocol = load_json(protocol_path)
    errors: list[str] = []
    samples = index.get("samples") or []
    by_kind: dict[str, int] = {}
    archetypes: set[str] = set()
    for s in samples:
        kind = str(s.get("kind"))
        by_kind[kind] = by_kind.get(kind, 0) + 1
        if kind == "prototype":
            archetypes.add(str(s.get("archetype")))
        if not s.get("expectedComponents"):
            errors.append("样本 %s expectedComponents 为空" % s.get("id"))
        if not s.get("expectedTexts"):
            errors.append("样本 %s expectedTexts 为空" % s.get("id"))
        if s.get("captureStatus") != "captured":
            errors.append("样本 %s captureStatus=%s" % (s.get("id"), s.get("captureStatus")))
        asset = root / "spec/studio/visual-samples" / str(s.get("assetPath"))
        if not asset.exists():
            errors.append("样本 %s 缺少参考图 %s" % (s.get("id"), s.get("assetPath")))
        else:
            if sha256_file(asset) != s.get("assetSha256"):
                errors.append("样本 %s 参考图 sha256 与索引不一致" % s.get("id"))
            try:
                dims = png_dimensions(asset)
            except EvalError as exc:
                errors.append(str(exc))
                dims = (0, 0)
            vp = s.get("viewport") or {}
            if dims != (int(vp.get("width", 0)), int(vp.get("height", 0))) or dims != (1440, 900):
                errors.append("样本 %s 参考图尺寸 %s 与视口 %s 不一致" % (s.get("id"), dims, vp))
        if s.get("fixtureRef") not in (fixtures.get("fixtures") or {}):
            errors.append("样本 %s fixtureRef=%s 未在夹具中定义" % (s.get("id"), s.get("fixtureRef")))
    if len(samples) < 20:
        errors.append("样本总数 %d < 20" % len(samples))
    if by_kind.get("prototype", 0) < 12 or len(archetypes) < 12:
        errors.append("prototype 样本 %d / archetype %d 未覆盖 12 类原型" % (by_kind.get("prototype", 0), len(archetypes)))
    if by_kind.get("chart", 0) < 1:
        errors.append("缺少 chart 样本")
    if by_kind.get("url", 0) < 10:
        errors.append("url 样本 %d < 10" % by_kind.get("url", 0))
    for fid, fx in (fixtures.get("fixtures") or {}).items():
        vp = fx.get("viewport") or {}
        if (vp.get("width"), vp.get("height")) != (1440, 900):
            errors.append("夹具 %s 视口非 1440×900" % fid)
        if fx.get("deviceScaleFactor") != 1:
            errors.append("夹具 %s deviceScaleFactor 非 1" % fid)
        if (fx.get("animations") or {}).get("mode") != "disabled":
            errors.append("夹具 %s 未禁用动画" % fid)
    # 阈值锚点：协议值不得低于 plan §3.1.1 数值（只升不降）
    protocol_thresholds = ((protocol.get("fidelity") or {}).get("thresholds") or {})
    for kind in KINDS:
        th = protocol_thresholds.get(kind) or {}
        anchor = PLAN_THRESHOLDS[kind]
        for key, need in anchor.items():
            got = th.get(key)
            if not isinstance(got, (int, float)):
                errors.append("protocol 阈值缺少 %s.%s" % (kind, key))
            elif float(got) < float(need) - 1e-12:
                errors.append("protocol 阈值被下调：%s.%s=%s < 锚点 %s" % (kind, key, got, need))
    return {
        "index": index,
        "fixtures": fixtures,
        "protocol": protocol,
        "protocolThresholds": protocol_thresholds,
        "errors": errors,
        "suite": {
            "path": INDEX_REL,
            "sampleSetVersion": index.get("sampleSetVersion"),
            "schemaVersion": index.get("schemaVersion"),
            "sha256": sha256_file(index_path),
            "sampleCount": len(samples),
            "byKind": by_kind,
            "archetypeCount": len(archetypes),
            "captureStatusCounts": index.get("counts", {}).get("captureStatus"),
            "fixtures": {
                "path": FIXTURES_REL,
                "fixtureSetVersion": fixtures.get("fixtureSetVersion"),
                "sha256": sha256_file(fixtures_path),
                "ids": sorted((fixtures.get("fixtures") or {}).keys()),
            },
            "protocol": {
                "path": PROTOCOL_REL,
                "protocolVersion": protocol.get("protocolVersion"),
                "sha256": sha256_file(protocol_path),
            },
        },
    }


def load_source_rows(root: Path) -> tuple[dict[str, dict[str, Any]], list[dict[str, Any]], list[str]]:
    errors: list[str] = []
    rows_by_sample: dict[str, dict[str, Any]] = {}
    sources_meta: list[dict[str, Any]] = []
    for src in SOURCES:
        path = root / src["results"]
        if not path.exists():
            errors.append("缺少源评测结果：%s" % src["results"])
            continue
        data = load_json(path)
        rows = data.get("results") or []
        base = root / src["artifactBase"]
        sample_ids: list[str] = []
        render_playwright = 0
        java2d = 0
        for row in rows:
            sid = str(row.get("sampleId"))
            kind = str(row.get("kind"))
            if kind not in src["kinds"]:
                errors.append("源 %s 含非预期类型样本 %s(%s)" % (src["name"], sid, kind))
            if sid in rows_by_sample:
                errors.append("样本 %s 在多个源中重复出现" % sid)
            sample_ids.append(sid)
            if row.get("status") != "SUCCEEDED":
                errors.append("源 %s 样本 %s status=%s" % (src["name"], sid, row.get("status")))
            m = row.get("metrics") or {}
            diff = row.get("diff") or {}
            if m.get("renderPlaywrightUsed") or diff.get("renderPlaywrightUsed") or m.get("renderMethod") == "playwright":
                render_playwright += 1
            if m.get("renderMethod") and m.get("renderMethod") != "playwright":
                java2d += 1
            row_th = row.get("thresholds")
            if isinstance(row_th, dict):
                for key in METRIC_KEYS:
                    got = row_th.get(key)
                    need = PLAN_THRESHOLDS[kind][key]
                    if not isinstance(got, (int, float)) or float(got) < float(need) - 1e-12:
                        errors.append("源 %s 样本 %s 阈值 %s=%s 低于锚点 %s" % (src["name"], sid, key, got, need))
            rows_by_sample[sid] = {"row": row, "source": src["name"], "artifactBase": base, "resultsPath": src["results"]}
        if len(rows) != src["rows"]:
            errors.append("源 %s 行数 %d != 预期 %d" % (src["name"], len(rows), src["rows"]))
        sources_meta.append({
            "name": src["name"],
            "path": src["results"],
            "sha256": sha256_file(path),
            "stage": data.get("stage"),
            "taskId": data.get("taskId"),
            "generatedAt": data.get("generatedAt"),
            "rows": len(rows),
            "kinds": src["kinds"],
            "artifactBase": src["artifactBase"],
            "sampleIds": sorted(sample_ids),
            "renderPlaywrightRows": render_playwright,
            "nonPlaywrightRenderRows": java2d,
            "renderMode": (data.get("render") or {}).get("mode"),
            "viewport": (data.get("render") or {}).get("viewport"),
            "animationsDisabled": (data.get("render") or {}).get("animationsDisabled"),
        })
    return rows_by_sample, sources_meta, errors


# ---------------------------------------------------------------------------
# 逐样本评测
# ---------------------------------------------------------------------------

def evaluate_sample(sample: dict[str, Any], entry: dict[str, Any], root: Path,
                    protocol_thresholds: dict[str, Any], enable_pixel: bool) -> dict[str, Any]:
    sid = str(sample["id"])
    kind = str(sample["kind"])
    row = entry["row"]
    base: Path = entry["artifactBase"]
    m = row.get("metrics") or {}
    diff = row.get("diff") or {}
    details = m.get("details") or {}
    # 阈值以 plan 锚点为准（validate_suite 已保证协议值不低于锚点）
    th = dict(PLAN_THRESHOLDS[kind])
    converged = bool(m.get("converged", diff.get("converged", False)))
    runner_metrics = {
        "componentMappingCoverage": m.get("componentMappingCoverage"),
        "textAccuracy": m.get("textAccuracy"),
        "chartRecognition": m.get("chartRecognition"),
        "blockStructureConsistency": m.get("blockStructureConsistency"),
        "ssim": m.get("ssim"),
        "pixelDiffRatio": m.get("pixelDiffRatio"),
        "meanAbsLumaDiff": details.get("meanAbsLumaDiff"),
        "diffRounds": m.get("diffRounds"),
        "converged": converged,
        "stopReason": m.get("stopReason") or diff.get("stopReason"),
        "renderMethod": m.get("renderMethod") or diff.get("renderMethod"),
        "renderPlaywrightUsed": bool(m.get("renderPlaywrightUsed") or diff.get("renderPlaywrightUsed")),
        "expectedChartTypes": m.get("expectedChartTypes") or [],
        "actualChartTypes": m.get("actualChartTypes") or [],
        "missingExpectedComponents": m.get("missingExpectedComponents") or [],
        "missingExpectedTexts": m.get("missingExpectedTexts") or [],
        "allPass": bool(row.get("allPass")),
        "failedChecks": list(row.get("failedChecks") or []),
    }
    perception = row.get("perception") or {}
    dom = perception.get("dom") if isinstance(perception, dict) else None
    if isinstance(dom, dict):
        runner_metrics["interactiveMappingCoverage"] = dom.get("interactiveMappingCoverage")
    else:
        runner_metrics["interactiveMappingCoverage"] = None

    checks: dict[str, bool] = {}
    for key in METRIC_KEYS:
        if key == "diffConvergence":
            actual = 1.0 if converged else 0.0
        else:
            actual = float(m.get(key) or 0.0)
        checks[key] = bool(actual >= th[key] - 1e-9)
    computed_failed = [k for k in METRIC_KEYS if not checks[k]]

    ref_path = root / "spec/studio/visual-samples" / str(sample["assetPath"])
    render_rel = (row.get("artifacts") or {}).get("renderDesktop")
    render_path = (base / str(render_rel)) if render_rel else None
    ref_info: dict[str, Any] = {"path": str(ref_path.relative_to(root)).replace("\\", "/"), "sha256": sha256_file(ref_path)}
    render_info: dict[str, Any] = {"path": (str(render_path.relative_to(root)).replace("\\", "/") if render_path else None),
                                   "sha256": sha256_file(render_path) if render_path and render_path.exists() else None}
    if ref_path.exists():
        try:
            w, h = png_dimensions(ref_path)
            ref_info["width"], ref_info["height"] = w, h
        except EvalError:
            pass
    if render_path and render_path.exists():
        try:
            w, h = png_dimensions(render_path)
            render_info["width"], render_info["height"] = w, h
        except EvalError:
            pass

    artifact_recomputed: dict[str, Any] = {"available": False, "reproducible": None}
    artifact_note = "未启用像素复算（缺 numpy/Pillow）"
    if enable_pixel and render_path and render_path.exists() and ref_path.exists():
        rec = recompute_image_metrics(ref_path, render_path)
        rep_ssim = float(m.get("ssim") or 0.0)
        rep_pix = float(m.get("pixelDiffRatio") or 0.0)
        rep_abs = float(details.get("meanAbsLumaDiff") or 0.0)
        delta_ssim = round(rec["ssim"] - rep_ssim, 6)
        delta_pix = round(rec["pixelDiffRatio"] - rep_pix, 6)
        delta_abs = round(rec["meanAbsLumaDiff"] - rep_abs, 4)
        reproducible = (abs(delta_ssim) <= ARTIFACT_TOL["ssim"]
                        and abs(delta_pix) <= ARTIFACT_TOL["pixelDiffRatio"]
                        and abs(delta_abs) <= ARTIFACT_TOL["meanAbsLumaDiff"])
        rounds = diff.get("roundRecords") or []
        round0_ssim = rounds[0].get("ssim") if rounds and isinstance(rounds[0], dict) else None
        artifact_recomputed = {
            "available": True,
            "ssim": rec["ssim"],
            "pixelDiffRatio": rec["pixelDiffRatio"],
            "meanAbsLumaDiff": rec["meanAbsLumaDiff"],
            "width": rec["width"],
            "height": rec["height"],
            "deltaSsim": delta_ssim,
            "deltaPixelDiffRatio": delta_pix,
            "deltaMeanAbsLumaDiff": delta_abs,
            "reproducible": bool(reproducible),
            "round0Ssim": round0_ssim,
            "round0Accepted": bool(rounds[0].get("accepted")) if rounds and isinstance(rounds[0], dict) else None,
        }
        if reproducible:
            artifact_note = "存档渲染 PNG 独立复算与 runner 报告值一致（容差内）"
        else:
            artifact_note = (
                "存档渲染 PNG 独立复算与 runner 报告值不一致（超出容差）："
                "diff 第 1 轮补丁 accepted=false（round0Ssim=%s，存档复算 ssim=%s，报告 ssim=%s）；"
                "疑似存档渲染图为被拒补丁轮而非接受态渲染；官方指标仍按 runner 报告值统计，"
                "同时保留存档复算值作独立性披露（不改口径/不降阈值）" % (round0_ssim, rec["ssim"], rep_ssim)
            )
    elif enable_pixel and (not render_path or not render_path.exists()):
        artifact_note = "缺少生成页渲染图，无法像素复算"

    return {
        "id": sid,
        "name": sample.get("name"),
        "kind": kind,
        "archetype": sample.get("archetype"),
        "instruction": sample.get("instruction") or sample.get("source"),
        "fixtureRef": sample.get("fixtureRef"),
        "source": entry["source"],
        "reference": ref_info,
        "render": render_info,
        "document": (row.get("artifacts") or {}).get("document"),
        "thresholds": th,
        "runnerMetrics": runner_metrics,
        "checks": checks,
        "failedChecks": computed_failed,
        "runnerChecksReconcile": sorted(computed_failed) == sorted(runner_metrics["failedChecks"]),
        "artifactRecomputed": artifact_recomputed,
        "artifactStateNote": artifact_note,
    }


# ---------------------------------------------------------------------------
# 聚合 / 阈值 / §3.1.1 / 残留
# ---------------------------------------------------------------------------

def _agg_rows(rows: list[dict[str, Any]]) -> dict[str, Any]:
    n = len(rows)
    if n == 0:
        return {"total": 0}
    def mean_of(getter) -> float:
        return round(sum(float(getter(r) or 0.0) for r in rows) / n, 6)
    means = {
        "componentMappingCoverage": mean_of(lambda r: r["runnerMetrics"].get("componentMappingCoverage")),
        "textAccuracy": mean_of(lambda r: r["runnerMetrics"].get("textAccuracy")),
        "chartRecognition": mean_of(lambda r: r["runnerMetrics"].get("chartRecognition")),
        "blockStructureConsistency": mean_of(lambda r: r["runnerMetrics"].get("blockStructureConsistency")),
        "ssim": mean_of(lambda r: r["runnerMetrics"].get("ssim")),
        "pixelDiffRatio": mean_of(lambda r: r["runnerMetrics"].get("pixelDiffRatio")),
        "meanAbsLumaDiff": mean_of(lambda r: r["runnerMetrics"].get("meanAbsLumaDiff")),
        "diffRounds": mean_of(lambda r: r["runnerMetrics"].get("diffRounds")),
    }
    conv = sum(1 for r in rows if r["runnerMetrics"].get("converged"))
    per_metric: dict[str, dict[str, int]] = {}
    for key in METRIC_KEYS:
        passed = conv if key == "diffConvergence" else sum(1 for r in rows if r["checks"].get(key))
        per_metric[key] = {"passed": int(passed), "total": n}
    art_vals = [r["artifactRecomputed"]["ssim"] for r in rows if (r.get("artifactRecomputed") or {}).get("available")]
    art_ssim_mean = round(sum(art_vals) / len(art_vals), 6) if len(art_vals) == n else None
    inter_vals = [r["runnerMetrics"].get("interactiveMappingCoverage") for r in rows
                  if r["runnerMetrics"].get("interactiveMappingCoverage") is not None]
    inter_mean = round(sum(float(v) for v in inter_vals) / len(inter_vals), 6) if inter_vals else None
    return {
        "total": n,
        "allPassCount": sum(1 for r in rows if not r["failedChecks"]),
        "means": means,
        "convergedCount": int(conv),
        "convergedRate": round(conv / n, 6),
        "perMetricPass": per_metric,
        "artifactSsimRecomputedMean": art_ssim_mean,
        "interactiveElementMappingMean": inter_mean,
        "sampleIds": [r["id"] for r in rows],
    }


def aggregate_samples(samples: list[dict[str, Any]]) -> dict[str, Any]:
    out: dict[str, Any] = {}
    for kind in KINDS:
        out[kind] = _agg_rows([s for s in samples if s["kind"] == kind])
    out["overall"] = _agg_rows(samples)
    return out


def build_threshold_checks(aggregates: dict[str, Any]) -> tuple[list[dict[str, Any]], list[dict[str, Any]]]:
    threshold_checks: list[dict[str, Any]] = []
    for kind in KINDS:
        agg = aggregates[kind]
        for key in METRIC_KEYS:
            actual = agg["convergedRate"] if key == "diffConvergence" else agg["means"][key]
            threshold = float(PLAN_THRESHOLDS[kind][key])
            threshold_checks.append({
                "id": "%s.%s" % (kind, key),
                "kind": kind,
                "metric": key,
                "actual": float(actual),
                "op": ">=",
                "threshold": threshold,
                "passed": bool(float(actual) >= threshold - 1e-9),
            })
    artifact_checks: list[dict[str, Any]] = []
    for kind in KINDS:
        agg = aggregates[kind]
        actual = agg.get("artifactSsimRecomputedMean")
        if actual is not None:
            threshold = float(PLAN_THRESHOLDS[kind]["ssim"])
            artifact_checks.append({
                "id": "artifact:%s.ssimRecomputed" % kind,
                "kind": kind,
                "metric": "ssimRecomputed",
                "actual": float(actual),
                "op": ">=",
                "threshold": threshold,
                "passed": bool(float(actual) >= threshold - 1e-9),
            })
    return threshold_checks, artifact_checks


def build_section311(samples: list[dict[str, Any]]) -> dict[str, Any]:
    out: dict[str, Any] = {}
    for group_name, cfg in SECTION311.items():
        rows = [s for s in samples if s["kind"] in cfg["kinds"]]
        agg = _agg_rows(rows)
        checks: list[dict[str, Any]] = []
        for key, threshold in cfg["thresholds"].items():
            if key == "interactiveElementMapping":
                actual = agg.get("interactiveElementMappingMean")
            elif key == "diffConvergence":
                actual = agg["convergedRate"]
            else:
                actual = agg["means"][key]
            checks.append({
                "metric": key,
                "actual": actual,
                "op": ">=",
                "threshold": float(threshold),
                "passed": bool(actual is not None and float(actual) >= float(threshold) - 1e-9),
            })
        out[group_name] = {
            "kinds": list(cfg["kinds"]),
            "total": agg["total"],
            "aggregates": {
                "componentMappingCoverage": agg["means"]["componentMappingCoverage"],
                "textAccuracy": agg["means"]["textAccuracy"],
                "chartRecognition": agg["means"]["chartRecognition"],
                "blockStructureConsistency": agg["means"]["blockStructureConsistency"],
                "ssim": agg["means"]["ssim"],
                "convergedRate": agg["convergedRate"],
                "interactiveElementMapping": agg.get("interactiveElementMappingMean"),
            },
            "checks": checks,
            "allPassed": all(c["passed"] for c in checks),
            "allPassCount": sum(1 for r in rows if not r["failedChecks"]),
        }
    return out


def build_artifact_integrity(samples: list[dict[str, Any]]) -> dict[str, Any]:
    available = [s for s in samples if (s.get("artifactRecomputed") or {}).get("available")]
    mismatches: list[dict[str, Any]] = []
    for s in available:
        a = s["artifactRecomputed"]
        if not a.get("reproducible"):
            mismatches.append({
                "sampleId": s["id"],
                "kind": s["kind"],
                "reportedSsim": round(float(s["runnerMetrics"].get("ssim") or 0.0), 6),
                "recomputedSsim": a["ssim"],
                "deltaSsim": a["deltaSsim"],
                "reportedPixelDiffRatio": round(float(s["runnerMetrics"].get("pixelDiffRatio") or 0.0), 6),
                "recomputedPixelDiffRatio": a["pixelDiffRatio"],
                "reportedMeanAbsLumaDiff": round(float(s["runnerMetrics"].get("meanAbsLumaDiff") or 0.0), 4),
                "recomputedMeanAbsLumaDiff": a["meanAbsLumaDiff"],
                "round0Ssim": a.get("round0Ssim"),
                "round0Accepted": a.get("round0Accepted"),
                "note": s["artifactStateNote"],
            })
    return {
        "available": bool(available),
        "recomputedSamples": len(available),
        "totalSamples": len(samples),
        "reproducibleSamples": sum(1 for s in available if s["artifactRecomputed"].get("reproducible")),
        "mismatchSamples": [m["sampleId"] for m in mismatches],
        "mismatches": mismatches,
        "tolerance": dict(ARTIFACT_TOL),
        "method": "numpy 灰度 SSIM（8×8 窗口，luma=0.299R+0.587G+0.114B，C1=(0.01*255)^2，C2=(0.03*255)^2）+ 像素差比例(|Δluma|>24) + 平均亮度差；与 VisionImageMetrics.java 同口径",
    }


def build_residuals(samples: list[dict[str, Any]], threshold_checks: list[dict[str, Any]],
                    artifact_checks: list[dict[str, Any]], artifact_integrity: dict[str, Any]) -> list[dict[str, Any]]:
    residuals: list[dict[str, Any]] = []
    for c in threshold_checks:
        if not c["passed"]:
            residuals.append({
                "id": c["id"],
                "category": "contract_threshold",
                "metric": c["id"],
                "actual": c["actual"],
                "op": c["op"],
                "threshold": c["threshold"],
                "note": "vision-protocol fidelity.thresholds 契约阈值未达（未下调阈值、未改样本期望；如实登记）",
            })
    for c in artifact_checks:
        if not c["passed"]:
            residuals.append({
                "id": c["id"],
                "category": "artifact_integrity",
                "metric": c["id"],
                "actual": c["actual"],
                "op": c["op"],
                "threshold": c["threshold"],
                "note": "存档渲染 PNG 独立复算均值未达阈值（官方 runner 报告值见 thresholdChecks；不改官方口径、不降阈值）",
            })
    for m in artifact_integrity.get("mismatches") or []:
        residuals.append({
            "id": "artifact_mismatch:%s" % m["sampleId"],
            "category": "artifact_integrity",
            "metric": "%s.ssim(artifact-recomputed vs reported)" % m["sampleId"],
            "actual": m["recomputedSsim"],
            "op": "==",
            "threshold": m["reportedSsim"],
            "note": m["note"],
        })
    residuals.append({
        "id": "manual_acceptance",
        "category": "not_measured",
        "metric": "§3.1.1 人工验收≥85%",
        "actual": None,
        "op": ">=",
        "threshold": 0.85,
        "note": "需人工评审表（manual-review-form.md）；本执行器不替代人工评分（NOT_MEASURED）",
    })
    below = [s["id"] for s in samples if s["failedChecks"]]
    if below:
        residuals.append({
            "id": "per_sample_below_threshold",
            "category": "per_sample",
            "metric": "样本级 allPass",
            "actual": "%d/%d" % (len(below), len(samples)),
            "op": None,
            "threshold": None,
            "sampleIds": below,
            "note": "存在样本级阈值未达的样本（聚合口径见 aggregates；未改阈值/未剔除样本）",
        })
    return residuals


def build_failure_classification(samples: list[dict[str, Any]], artifact_integrity: dict[str, Any]) -> dict[str, Any]:
    per_metric = {k: 0 for k in METRIC_KEYS}
    below: list[str] = []
    for s in samples:
        if s["failedChecks"]:
            below.append(s["id"])
        for k in s["failedChecks"]:
            if k in per_metric:
                per_metric[k] += 1
    return {
        "belowThresholdSampleCount": len(below),
        "belowThresholdSampleIds": below,
        "perMetricFailedSampleCount": per_metric,
        "artifactNotReproducibleCount": len(artifact_integrity.get("mismatchSamples") or []),
        "artifactNotReproducibleSampleIds": list(artifact_integrity.get("mismatchSamples") or []),
    }


def build_problems(samples: list[dict[str, Any]], threshold_checks: list[dict[str, Any]],
                   artifact_checks: list[dict[str, Any]], artifact_integrity: dict[str, Any]) -> list[str]:
    problems: list[str] = []
    for c in threshold_checks:
        if not c["passed"]:
            problems.append("契约阈值未达 %s=%s < %s" % (c["id"], c["actual"], c["threshold"]))
    for c in artifact_checks:
        if not c["passed"]:
            problems.append("存档渲染复算未达 %s=%s < %s" % (c["id"], c["actual"], c["threshold"]))
    for m in artifact_integrity.get("mismatches") or []:
        problems.append(
            "存档渲染图与 runner 报告不一致：%s reportedSsim=%s recomputedSsim=%s delta=%s"
            % (m["sampleId"], m["reportedSsim"], m["recomputedSsim"], m["deltaSsim"])
        )
    problems.append("人工验收≥85% 未执行（NOT_MEASURED，需人工评审表）")
    return problems


# ---------------------------------------------------------------------------
# 评测主流程
# ---------------------------------------------------------------------------

def run_evaluation(root: Path, out_dir: Path, write: bool = True) -> dict[str, Any]:
    t0 = time.time()
    vs = validate_suite(root)
    errors = list(vs["errors"])
    rows_by_sample, sources_meta, source_errors = load_source_rows(root)
    errors.extend(source_errors)
    samples_in = vs["index"].get("samples") or []
    index_ids = [str(s["id"]) for s in samples_in]
    missing = [sid for sid in index_ids if sid not in rows_by_sample]
    extra = [sid for sid in rows_by_sample if sid not in set(index_ids)]
    if missing:
        errors.append("样本集有而源结果缺少：%s" % ", ".join(missing))
    if extra:
        errors.append("源结果有而样本集缺少：%s" % ", ".join(extra))
    if errors:
        raise EvalError("输入校验失败：\n  - " + "\n  - ".join(errors))

    enable_pixel = pixel_deps()[0] is not None
    samples = [
        evaluate_sample(s, rows_by_sample[str(s["id"])], root, vs["protocolThresholds"], enable_pixel)
        for s in samples_in
    ]
    reconcile_bad = [s["id"] for s in samples if not s["runnerChecksReconcile"]]
    if reconcile_bad:
        raise EvalError("逐样本判定与 runner failedChecks 不一致：%s" % ", ".join(reconcile_bad))

    aggregates = aggregate_samples(samples)
    threshold_checks, artifact_checks = build_threshold_checks(aggregates)
    section311 = build_section311(samples)
    artifact_integrity = build_artifact_integrity(samples)
    residuals = build_residuals(samples, threshold_checks, artifact_checks, artifact_integrity)
    failure_classification = build_failure_classification(samples, artifact_integrity)
    problems = build_problems(samples, threshold_checks, artifact_checks, artifact_integrity)

    failed_checks = [c for c in threshold_checks if not c["passed"]]
    failed_artifacts = [c for c in artifact_checks if not c["passed"]]
    section311_auto_ok = all(g["allPassed"] for g in section311.values())
    artifact_bad = bool(artifact_integrity.get("mismatches")) or bool(failed_artifacts)
    manual_executed = False  # 本执行器不做人工评分
    if not section311_auto_ok:
        status = "NOT_MET"
    elif failed_checks or artifact_bad or not manual_executed:
        status = "PASS_WITH_LIMITATIONS"
    else:
        status = "passed"
    gate_verdict = "RESIDUAL_NOT_MET" if (failed_checks or artifact_bad) else (
        "PASS_WITH_NOT_MEASURED" if not manual_executed else "PASSED"
    )

    section311_checks = [c for g in section311.values() for c in g["checks"]]
    report: dict[str, Any] = {
        "schemaVersion": SCHEMA_VERSION,
        "task": TASK,
        "taskId": TASK,
        "phase": "P4",
        "title": "视觉保真度评测与迭代门禁（E-EVAL 视觉部分）",
        "scriptVersion": SCRIPT_VERSION,
        "generatedAt": now_iso(),
        "script": {"path": SCRIPT_REL, "sha256": sha256_file(root / SCRIPT_REL)},
        "status": status,
        "gateVerdict": gate_verdict,
        "suite": vs["suite"],
        "thresholds": {
            "protocolPath": PROTOCOL_REL,
            "protocolSha256": vs["suite"]["protocol"]["sha256"],
            "values": {k: dict(v) for k, v in PLAN_THRESHOLDS.items()},
            "planAnchor": {k: dict(v) for k, v in PLAN_THRESHOLDS.items()},
            "preserved": True,
            "note": "阈值来自 vision-protocol fidelity.thresholds 与 plan §3.1.1，protocol 值低于锚点即输入校验失败（不降阈值）",
        },
        "sources": sources_meta,
        "sampleCount": len(samples),
        "aggregates": aggregates,
        "thresholdChecks": threshold_checks,
        "artifactChecks": artifact_checks,
        "thresholdGate": {
            "status": "passed" if not failed_checks else "failed",
            "passedCount": len(threshold_checks) - len(failed_checks),
            "total": len(threshold_checks),
            "failedIds": [c["id"] for c in failed_checks],
        },
        "artifactGate": {
            "status": "passed" if not artifact_bad else "failed",
            "reproducibleSamples": artifact_integrity.get("reproducibleSamples"),
            "recomputedSamples": artifact_integrity.get("recomputedSamples"),
            "mismatchSampleIds": list(artifact_integrity.get("mismatchSamples") or []),
            "failedCheckIds": [c["id"] for c in failed_artifacts],
        },
        "section311": section311,
        "section311Gate": {
            "status": "passed" if section311_auto_ok else "failed",
            "passedCount": sum(1 for c in section311_checks if c["passed"]),
            "total": len(section311_checks),
            "notMeasured": ["manualAcceptance"],
            "referenced": ["previewApplyRollback"],
        },
        "manualReview": {
            "status": "NOT_MEASURED",
            "threshold": 0.85,
            "form": OUT_REL + "/manual-review-form.md",
            "note": "§3.1.1 人工验收≥85% 需人工评分表；本执行器不替代人工（不得宣称已通过）",
        },
        "previewApplyRollback": REFERENCE_EVIDENCE["previewApplyRollback"],
        "artifactIntegrity": artifact_integrity,
        "failureClassification": failure_classification,
        "residuals": residuals,
        "problems": problems,
        "limitations": [
            "本评测（AI-23）消费 AI-21 P2 回归与 AI-22 R3 的真实评测产物（真实 Playwright 草稿渲染截图 + 真实 VLM/视觉管线生成的 UI Document 与指标），并对其参考图/渲染图做独立像素级复算；不重新调用模型生成页面、不重新启动浏览器抓取 URL（重跑真实生成需 AI-21/22 的 Java runner 与模型/网络）。",
            "CSV 存档渲染图可复现性：26 样本中 24 个存档渲染 PNG 复算 SSIM 与 runner 报告值一致（容差 ≤0.002）；2 个 URL 样本（url-mdn-form-reference、url-mui-text-field）不一致——diff 第 1 轮补丁 accepted=false，存档 PNG 疑似为被拒补丁轮渲染而非接受态渲染；官方指标仍用 runner 报告值，同时披露存档复算值（URL 平均 SSIM 0.8542 报告值 vs 0.8496 存档复算）。",
            "URL diffConvergence 0.60 低于 vision-protocol 契约阈值 0.90（§3.1.1 URL 行未列收敛项；AI-22 R3 遗留转 AI-23）；未降阈值，如实登记。",
            "13/26 样本存在样本级阈值未达（8 proto/chart + 5 url），聚合口径（§3.1.1 两种输入形态 16/10 样本）全部达标；样本级 allPassCount 13/26，失败样本已归档 failure-samples.json 作为回归集。",
            "按类型（prototype/chart/url）分别套用 vision-protocol 阈值时另有 2 项细则未达：prototype.diffConvergence=10/12=0.8333<0.85、chart.blockStructureConsistency=0.8705<0.90（§3.1.1 图片输入形态按 16 样本合并口径 14/16=0.875 与 0.9312 达标；两项均已进入残留、未降阈值）。",
            "URL 平均 SSIM 由逐样本 4 位小数值求均得 0.85415（AI-22 汇总记 0.8542，属舍入表示差；二者均 ≥0.85）；存档渲染 PNG 独立复算均值为 0.84957（低于 0.85，见 artifactIntegrity）。",
            "人工验收≥85% 未执行（NOT_MEASURED，需人工评审表）；预览/应用/回滚引用 P3/FE-09 证据，不在本执行器重复执行。",
            "prototype/chart 参考图为原型 DSL 确定性 HTML/CSS 渲染器产物（非 Studio 运行时 Naive UI/ECharts 像素基线）；URL 参考为公网 live 页面截图，内容可能随时间漂移；外部图片/图标按策略占位影响 SSIM。",
        ],
        "repro": {
            "command": "py -3 scripts/ai-native/eval_studio_ai23.py --live",
            "python": sys.version.split()[0],
            "deps": dep_versions(),
            "elapsedSec": round(time.time() - t0, 3),
        },
    }
    if not enable_pixel:
        report["problems"].append("像素复算未执行：缺 numpy/Pillow（artifactIntegrity.available=false）")
        report["warnings"] = ["像素复算未执行：缺 numpy/Pillow"]

    if write:
        out_dir.mkdir(parents=True, exist_ok=True)
        dump_json(out_dir / "e_eval.json", report)
        dump_json(out_dir / "samples-results.json", {
            "task": TASK, "schemaVersion": SCHEMA_VERSION, "generatedAt": report["generatedAt"],
            "sampleCount": len(samples), "samples": samples,
        })
        failure_samples = [s for s in samples if s["failedChecks"] or not (s["artifactRecomputed"].get("reproducible", True))]
        dump_json(out_dir / "failure-samples.json", {
            "task": TASK, "generatedAt": report["generatedAt"], "count": len(failure_samples),
            "note": "失败样本归档与回归集：样本级阈值未达或存档渲染复算不一致的样本；重跑时需逐样本对比本文件指标（不回退）。",
            "failureClassification": failure_classification,
            "samples": failure_samples,
        })
        baseline = {
            "task": TASK,
            "schemaVersion": SCHEMA_VERSION,
            "scriptVersion": SCRIPT_VERSION,
            "generatedAt": report["generatedAt"],
            "suiteSha256": report["suite"]["sha256"],
            "thresholds": report["thresholds"]["values"],
            "sources": [{"name": s["name"], "path": s["path"], "sha256": s["sha256"]} for s in sources_meta],
            "samples": [
                {
                    "id": s["id"],
                    "kind": s["kind"],
                    "referenceSha256": s["reference"].get("sha256"),
                    "renderSha256": s["render"].get("sha256"),
                    "official": {
                        "componentMappingCoverage": s["runnerMetrics"].get("componentMappingCoverage"),
                        "textAccuracy": s["runnerMetrics"].get("textAccuracy"),
                        "chartRecognition": s["runnerMetrics"].get("chartRecognition"),
                        "blockStructureConsistency": s["runnerMetrics"].get("blockStructureConsistency"),
                        "ssim": s["runnerMetrics"].get("ssim"),
                        "pixelDiffRatio": s["runnerMetrics"].get("pixelDiffRatio"),
                        "diffRounds": s["runnerMetrics"].get("diffRounds"),
                        "converged": s["runnerMetrics"].get("converged"),
                        "failedChecks": s["failedChecks"],
                    },
                    "artifactRecomputed": {
                        "available": s["artifactRecomputed"].get("available"),
                        "ssim": s["artifactRecomputed"].get("ssim"),
                        "pixelDiffRatio": s["artifactRecomputed"].get("pixelDiffRatio"),
                        "reproducible": s["artifactRecomputed"].get("reproducible"),
                    },
                }
                for s in samples
            ],
        }
        dump_json(out_dir / "baseline.json", baseline)
        write_text(out_dir / "REPORT.md", render_report(report, samples))
        write_text(out_dir / "reports" / "eval.md", render_report(report, samples))
        write_text(out_dir / "manual-review-form.md", render_manual_review(samples))
    return report


# ---------------------------------------------------------------------------
# 文档渲染
# ---------------------------------------------------------------------------

def _fmt_pct(v: Any) -> str:
    if v is None:
        return "N/A"
    return "%.2f%%" % (float(v) * 100.0)


def render_report(report: dict[str, Any], samples: list[dict[str, Any]]) -> str:
    agg = report["aggregates"]
    lines: list[str] = []
    lines.append("# STUDIO-AI-23 视觉保真度评测报告（E-EVAL 视觉部分）")
    lines.append("")
    lines.append("- 任务：`%s`｜脚本 `%s`（%s，sha256 `%s`）｜生成时间：%s" % (
        TASK, SCRIPT_REL, SCRIPT_VERSION, report["script"]["sha256"][:16], report["generatedAt"]))
    lines.append("- 样本集：`%s`（sampleSetVersion=%s，%d 样本：prototype %d / chart %d / url %d，sha256 `%s`）" % (
        report["suite"]["path"], report["suite"].get("sampleSetVersion"), report["sampleCount"],
        report["suite"]["byKind"].get("prototype", 0), report["suite"]["byKind"].get("chart", 0),
        report["suite"]["byKind"].get("url", 0), report["suite"]["sha256"]))
    lines.append("- 状态：**%s**（gateVerdict=%s）｜§3.1.1 自动检查 %d/%d 通过｜契约阈值检查 %d/%d 通过｜存档渲染复算可复现 %s/%s" % (
        report["status"], report["gateVerdict"],
        report["section311Gate"]["passedCount"], report["section311Gate"]["total"],
        report["thresholdGate"]["passedCount"], report["thresholdGate"]["total"],
        report["artifactGate"]["reproducibleSamples"], report["artifactGate"]["recomputedSamples"]))
    lines.append("")
    lines.append("## 1. 数据来源（真实评测产物）")
    lines.append("")
    lines.append("| 源 | 任务 | 阶段 | 生成时间 | 行数 | sha256 | 渲染 |")
    lines.append("| --- | --- | --- | --- | --- | --- | --- |")
    for s in report["sources"]:
        lines.append("| %s | %s | %s | %s | %d | `%s` | %s（Playwright %d/%d，视口 %s，禁动画 %s） |" % (
            s["name"], s.get("taskId"), s.get("stage"), s.get("generatedAt"), s["rows"], s["sha256"][:16],
            s.get("renderMode"), s.get("renderPlaywrightRows", 0), s["rows"], s.get("viewport"), s.get("animationsDisabled")))
    lines.append("")
    lines.append("## 2. 按类型聚合与阈值判定（vision-protocol fidelity.thresholds，未下调）")
    lines.append("")
    lines.append("| 类型 | 样本 | 组件映射 | 文本 | 图表 | 区块结构 | SSIM(报告) | SSIM(存档复算) | 收敛率 | allPass |")
    lines.append("| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |")
    for kind in KINDS + ["overall"]:
        a = agg[kind]
        m = a["means"]
        lines.append("| %s | %d | %s | %s | %s | %s | %s | %s | %s（%d/%d） | %d |" % (
            kind, a["total"], _fmt_pct(m["componentMappingCoverage"]), _fmt_pct(m["textAccuracy"]),
            _fmt_pct(m["chartRecognition"]), _fmt_pct(m["blockStructureConsistency"]), _fmt_pct(m["ssim"]),
            _fmt_pct(a.get("artifactSsimRecomputedMean")), _fmt_pct(a["convergedRate"]), a["convergedCount"], a["total"],
            a["allPassCount"]))
    lines.append("")
    lines.append("### 契约阈值检查（%d 项）" % len(report["thresholdChecks"]))
    lines.append("")
    lines.append("| 检查 | 实测 | 运算符 | 阈值 | 结果 |")
    lines.append("| --- | --- | --- | --- | --- |")
    for c in report["thresholdChecks"]:
        lines.append("| %s | %.4f | %s | %.2f | %s |" % (c["id"], c["actual"], c["op"], c["threshold"], "PASS" if c["passed"] else "**FAIL**"))
    for c in report["artifactChecks"]:
        lines.append("| %s | %.4f | %s | %.2f | %s |" % (c["id"], c["actual"], c["op"], c["threshold"], "PASS" if c["passed"] else "**FAIL**"))
    lines.append("")
    lines.append("## 3. §3.1.1 指标对照")
    lines.append("")
    for group_name, g in report["section311"].items():
        lines.append("**%s**（%s，%d 样本，allPass %d）" % (group_name, "/".join(g["kinds"]), g["total"], g["allPassCount"]))
        lines.append("")
        lines.append("| 指标 | 实测 | 阈值 | 结果 |")
        lines.append("| --- | --- | --- | --- |")
        for c in g["checks"]:
            lines.append("| %s | %s | %.2f | %s |" % (c["metric"], _fmt_pct(c["actual"]), c["threshold"], "PASS" if c["passed"] else "**FAIL**"))
        lines.append("")
    lines.append("- 人工验收 ≥85%%：**%s**（表：`%s`）" % (report["manualReview"]["status"], report["manualReview"]["form"]))
    lines.append("- 生成页可预览/可应用/可回滚：%s（引用 %s）" % (
        report["previewApplyRollback"]["status"], "、".join(report["previewApplyRollback"]["evidence"])))
    lines.append("")
    lines.append("## 4. 存档渲染 PNG 独立像素级复算")
    lines.append("")
    ai = report["artifactIntegrity"]
    lines.append("- 复算口径：%s" % ai["method"])
    lines.append("- 复算样本 %d/%d；与 runner 报告值一致（容差 ssim≤%s、pixelDiffRatio≤%s、meanAbsLumaDiff≤%s）%d 个；不一致 %d 个：%s" % (
        ai["recomputedSamples"], ai["totalSamples"], ai["tolerance"]["ssim"], ai["tolerance"]["pixelDiffRatio"],
        ai["tolerance"]["meanAbsLumaDiff"], ai["reproducibleSamples"], len(ai["mismatches"]),
        "、".join(ai["mismatchSamples"]) or "无"))
    for mm in ai["mismatches"]:
        lines.append("  - `%s`：reportSsim=%s，存档复算 ssim=%s（delta=%s），round0Ssim=%s（accepted=%s）；pixelDiffRatio %s→%s，meanAbs %s→%s" % (
            mm["sampleId"], mm["reportedSsim"], mm["recomputedSsim"], mm["deltaSsim"], mm["round0Ssim"], mm["round0Accepted"],
            mm["reportedPixelDiffRatio"], mm["recomputedPixelDiffRatio"], mm["reportedMeanAbsLumaDiff"], mm["recomputedMeanAbsLumaDiff"]))
    lines.append("")
    lines.append("## 5. 失败样本归档与回归集")
    lines.append("")
    fc = report["failureClassification"]
    lines.append("- 样本级失败（低于样本级阈值）：%d/%d；按指标计数：%s" % (
        fc["belowThresholdSampleCount"], report["sampleCount"],
        "、".join("%s=%d" % (k, v) for k, v in fc["perMetricFailedSampleCount"].items() if v)))
    lines.append("- 存档渲染复算不一致：%d（%s）" % (fc["artifactNotReproducibleCount"], "、".join(fc["artifactNotReproducibleSampleIds"]) or "无"))
    fail_count = sum(1 for s in samples if s["failedChecks"] or not ((s.get("artifactRecomputed") or {}).get("reproducible", True)))
    lines.append("- 失败样本明细见 `%s/failure-samples.json`（%d 条）；逐样本结果见 `%s/samples-results.json`；回归基线见 `%s/baseline.json`" % (
        OUT_REL, fail_count, OUT_REL, OUT_REL))
    lines.append("")
    lines.append("## 6. 残留（如实登记，不降阈值）")
    lines.append("")
    for r in report["residuals"]:
        lines.append("- `%s`（%s）：%s" % (r["id"], r["category"], r.get("note", "")))
    lines.append("")
    lines.append("## 7. 局限")
    lines.append("")
    for lim in report["limitations"]:
        lines.append("- %s" % lim)
    lines.append("")
    lines.append("## 8. 复现")
    lines.append("")
    lines.append("```")
    lines.append("py -3 scripts/ai-native/eval_studio_ai23.py --live     # 重新生成全部证据")
    lines.append("py -3 scripts/ai-native/eval_studio_ai23.py --verify   # CI 确定性门禁（不调用模型/浏览器/网络）")
    lines.append("```")
    lines.append("")
    lines.append("Python %s；numpy=%s；Pillow=%s；耗时 %ss。" % (
        report["repro"]["python"], report["repro"]["deps"]["numpy"], report["repro"]["deps"]["pillow"],
        report["repro"]["elapsedSec"]))
    lines.append("")
    return "\n".join(lines)


def render_manual_review(samples: list[dict[str, Any]]) -> str:
    lines: list[str] = []
    lines.append("# STUDIO-AI-23 视觉保真人工评分表（可选人工评审，当前 NOT_MEASURED）")
    lines.append("")
    lines.append("- 目的：补齐 §3.1.1「人工验收 ≥85%」指标；本执行器只做自动化指标，不替代人工主观评分。")
    lines.append("- 评分口径：并排查看「参考图 vs 生成页渲染图」，按 0–5 分评分；≥4 分记「达标」；达标样本数 / 总样本数 ≥ 85%（26 样本时 ≥ 23 个）为人工验收通过。")
    lines.append("- 当前状态：**NOT_MEASURED**（未采集，不得宣称人工验收已通过）。")
    lines.append("- 待填：评审人 / 日期 / 结论。")
    lines.append("")
    lines.append("| 样本 | 类型 | 参考图 | 生成页渲染图 | 评分(0-5) | 是否达标(≥4) | 备注 |")
    lines.append("| --- | --- | --- | --- | --- | --- | --- |")
    for s in samples:
        lines.append("| %s | %s | `%s` | `%s` | | | |" % (
            s["id"], s["kind"], s["reference"].get("path"), s["render"].get("path")))
    lines.append("")
    return "\n".join(lines)


# ---------------------------------------------------------------------------
# CI 确定性门禁 --verify
# ---------------------------------------------------------------------------

def _diff_values(prefix: str, a: Any, b: Any, out: list[str], tol: float = 1e-9) -> None:
    if isinstance(a, bool) or isinstance(b, bool) or a is None or b is None or isinstance(a, str) or isinstance(b, str):
        if a != b:
            out.append("%s: expected %r found %r" % (prefix, a, b))
        return
    if isinstance(a, (int, float)) and isinstance(b, (int, float)):
        if abs(float(a) - float(b)) > tol:
            out.append("%s: expected %r found %r" % (prefix, a, b))
        return
    if isinstance(a, dict) and isinstance(b, dict):
        for k in a:
            if k not in b:
                out.append("%s.%s: missing in stored" % (prefix, k))
            else:
                _diff_values("%s.%s" % (prefix, k), a[k], b[k], out, tol)
        return
    if isinstance(a, list) and isinstance(b, list):
        if len(a) != len(b):
            out.append("%s: length expected %d found %d" % (prefix, len(a), len(b)))
            return
        for i, (x, y) in enumerate(zip(a, b)):
            _diff_values("%s[%d]" % (prefix, i), x, y, out, tol)
        return
    if a != b:
        out.append("%s: expected %r found %r" % (prefix, a, b))


def verify(root: Path, out_dir: Path) -> int:
    errors: list[str] = []
    warnings: list[str] = []
    e_eval_path = out_dir / "e_eval.json"
    sr_path = out_dir / "samples-results.json"
    base_path = out_dir / "baseline.json"
    fail_path = out_dir / "failure-samples.json"
    for p in (e_eval_path, sr_path, base_path, fail_path):
        if not p.exists():
            print("[studio-ai23-eval] VERIFY FAIL: 缺少证据文件 %s（需先执行 --live）" % p)
            return 1
    e_eval = load_json(e_eval_path)
    sr = load_json(sr_path)
    baseline = load_json(base_path)
    failure_doc = load_json(fail_path)

    try:
        vs = validate_suite(root)
    except EvalError as exc:
        print("[studio-ai23-eval] VERIFY FAIL: %s" % exc)
        return 1
    errors.extend(vs["errors"])

    # 1) 样本集 / 源结果 / 阈值未被下调
    if vs["suite"]["sha256"] != e_eval.get("suite", {}).get("sha256"):
        errors.append("样本集 index.json sha256 变化：当前 %s != e_eval %s（需重跑 --live）" % (
            vs["suite"]["sha256"], e_eval.get("suite", {}).get("sha256")))
    if vs["suite"]["fixtures"]["sha256"] != e_eval.get("suite", {}).get("fixtures", {}).get("sha256"):
        errors.append("fixtures.json sha256 变化（需重跑 --live）")
    if vs["suite"]["protocol"]["sha256"] != e_eval.get("suite", {}).get("protocol", {}).get("sha256"):
        errors.append("vision-protocol/v1.json sha256 变化（需重跑 --live）")
    if e_eval.get("thresholds", {}).get("values") != PLAN_THRESHOLDS:
        errors.append("e_eval 阈值与 plan 锚点不一致（疑似下调阈值）")
    recorded_sources = {s["name"]: s for s in (e_eval.get("sources") or [])}
    for src in SOURCES:
        path = root / src["results"]
        if not path.exists():
            errors.append("缺少源结果文件 %s" % src["results"])
            continue
        rec = recorded_sources.get(src["name"])
        if not rec:
            errors.append("e_eval 缺少源 %s 记录" % src["name"])
            continue
        if sha256_file(path) != rec.get("sha256"):
            errors.append("源结果 %s sha256 变化（需重跑 --live）" % src["results"])

    samples = sr.get("samples") or []
    if len(samples) != e_eval.get("sampleCount"):
        errors.append("samples-results 样本数 %d != e_eval.sampleCount %s" % (len(samples), e_eval.get("sampleCount")))
    # 源结果行与逐样本记录一致性（runnerMetrics 与 failedChecks）
    rows_by_sample, _, src_errors = load_source_rows(root)
    errors.extend(src_errors)
    for s in samples:
        entry = rows_by_sample.get(s["id"])
        if not entry:
            errors.append("samples-results 样本 %s 不在源结果中" % s["id"])
            continue
        row = entry["row"]
        m = row.get("metrics") or {}
        rm = s.get("runnerMetrics") or {}
        for key in ("componentMappingCoverage", "textAccuracy", "chartRecognition", "blockStructureConsistency", "ssim"):
            _diff_values("sample[%s].runnerMetrics.%s" % (s["id"], key), m.get(key), rm.get(key), errors)
        if sorted(row.get("failedChecks") or []) != sorted(s.get("failedChecks") or []):
            errors.append("sample[%s].failedChecks 与源结果不一致" % s["id"])
        if bool(row.get("allPass")) != bool(rm.get("allPass")):
            errors.append("sample[%s].allPass 与源结果不一致" % s["id"])
        if bool(m.get("converged", (row.get("diff") or {}).get("converged", False))) != bool(rm.get("converged")):
            errors.append("sample[%s].converged 与源结果不一致" % s["id"])
        if s.get("runnerChecksReconcile") is not True:
            errors.append("sample[%s] 样本级判定与 runner failedChecks 不一致" % s["id"])

    # 2) 从 samples-results 复算聚合 / 阈值 / §3.1.1 / 残留 / 失败分类，与 e_eval 对照
    aggregates = aggregate_samples(samples)
    _diff_values("aggregates", aggregates, e_eval.get("aggregates") or {}, errors, tol=1e-6)
    threshold_checks, artifact_checks = build_threshold_checks(aggregates)
    _diff_values("thresholdChecks", threshold_checks, e_eval.get("thresholdChecks") or [], errors, tol=1e-9)
    _diff_values("artifactChecks", artifact_checks, e_eval.get("artifactChecks") or [], errors, tol=1e-9)
    section311 = build_section311(samples)
    _diff_values("section311", section311, e_eval.get("section311") or {}, errors, tol=1e-6)
    artifact_integrity = build_artifact_integrity(samples)
    _diff_values("artifactIntegrity", {k: artifact_integrity[k] for k in ("recomputedSamples", "reproducibleSamples", "mismatchSamples")},
                 {k: (e_eval.get("artifactIntegrity") or {}).get(k) for k in ("recomputedSamples", "reproducibleSamples", "mismatchSamples")},
                 errors, tol=0)
    failure_classification = build_failure_classification(samples, artifact_integrity)
    _diff_values("failureClassification", failure_classification, e_eval.get("failureClassification") or {}, errors, tol=0)
    fail_ids = sorted(s["id"] for s in samples if s["failedChecks"] or not (s.get("artifactRecomputed") or {}).get("reproducible", True))
    if fail_ids != sorted(x["id"] for x in (failure_doc.get("samples") or [])):
        errors.append("failure-samples.json 与 samples-results 不一致")
    if failure_doc.get("count") != len(fail_ids):
        errors.append("failure-samples.json count != %d" % len(fail_ids))
    residuals = build_residuals(samples, threshold_checks, artifact_checks, artifact_integrity)
    resid_ids = sorted(r["id"] for r in residuals)
    stored_resid_ids = sorted(r["id"] for r in (e_eval.get("residuals") or []))
    if resid_ids != stored_resid_ids:
        errors.append("残留集不一致：复算 %s != e_eval %s" % (resid_ids, stored_resid_ids))
    unexpected = [i for i in resid_ids if i not in ACCEPTED_RESIDUAL_IDS]
    if unexpected:
        errors.append("出现未在已接受基线中的新失败/残留：%s" % ", ".join(unexpected))
    if not all(g["allPassed"] for g in section311.values()):
        errors.append("§3.1.1 自动指标未全部通过（存在 FAIL 项）")

    # 3) 与 baseline 回归基线一致
    if baseline.get("suiteSha256") != e_eval.get("suite", {}).get("sha256"):
        errors.append("baseline.suiteSha256 与 e_eval 不一致")
    base_samples = {x["id"]: x for x in (baseline.get("samples") or [])}
    if sorted(base_samples) != sorted(s["id"] for s in samples):
        errors.append("baseline 样本集合与 samples-results 不一致")
    else:
        for s in samples:
            b = base_samples[s["id"]]
            for key in ("componentMappingCoverage", "textAccuracy", "chartRecognition", "blockStructureConsistency",
                        "ssim", "pixelDiffRatio", "diffRounds", "converged"):
                _diff_values("baseline[%s].official.%s" % (s["id"], key), s["runnerMetrics"].get(key) if key != "converged" else bool(s["runnerMetrics"].get("converged")), b["official"].get(key), errors, tol=1e-6)
            if sorted(s["failedChecks"]) != sorted(b["official"].get("failedChecks") or []):
                errors.append("baseline[%s].failedChecks 不一致" % s["id"])
            ar = s.get("artifactRecomputed") or {}
            _diff_values("baseline[%s].artifactRecomputed.ssim" % s["id"], ar.get("ssim"), b["artifactRecomputed"].get("ssim"), errors, tol=1e-6)
            if bool(ar.get("reproducible")) != bool(b["artifactRecomputed"].get("reproducible")):
                errors.append("baseline[%s].artifactRecomputed.reproducible 不一致" % s["id"])
            if s["render"].get("sha256") != b.get("renderSha256"):
                errors.append("baseline[%s].renderSha256 不一致" % s["id"])
            if s["reference"].get("sha256") != b.get("referenceSha256"):
                errors.append("baseline[%s].referenceSha256 不一致" % s["id"])

    # 4) 可选：有 numpy/Pillow 时独立重算像素指标核对（存档复算值可复现）
    np, Image = pixel_deps()
    if np is not None and Image is not None:
        recomputed = 0
        for s in samples:
            ar = s.get("artifactRecomputed") or {}
            if not ar.get("available"):
                continue
            ref_path = root / s["reference"]["path"]
            render_path = root / s["render"]["path"]
            if not ref_path.exists() or not render_path.exists():
                errors.append("样本 %s 缺少图片文件（参考/渲染）" % s["id"])
                continue
            rec = recompute_image_metrics(ref_path, render_path)
            diffs = {
                "ssim": abs(rec["ssim"] - float(ar.get("ssim") or 0.0)),
                "pixelDiffRatio": abs(rec["pixelDiffRatio"] - float(ar.get("pixelDiffRatio") or 0.0)),
                "meanAbsLumaDiff": abs(rec["meanAbsLumaDiff"] - float(ar.get("meanAbsLumaDiff") or 0.0)),
            }
            if diffs["ssim"] > 1e-5 or diffs["pixelDiffRatio"] > 1e-5 or diffs["meanAbsLumaDiff"] > 1e-3:
                errors.append("样本 %s 像素复算与 samples-results 不一致：%s" % (s["id"], diffs))
            recomputed += 1
        if recomputed == 0:
            errors.append("samples-results 无像素复算记录（artifactRecomputed.available 全为 false）")
        pixel_note = "像素复算 %d 样本核对一致" % recomputed
    else:
        pixel_note = "像素复算跳过（缺 numpy/Pillow，仅做结构与派生一致性校验）"
        warnings.append(pixel_note)

    if errors:
        print("[studio-ai23-eval] VERIFY FAIL errors=%d" % len(errors))
        for e in errors[:30]:
            print("  - %s" % e)
        return 1
    print("[studio-ai23-eval] VERIFY PASS status=%s samples=%d contractChecks=%d/%d section311=%d/%d residuals=%s" % (
        e_eval.get("status"), len(samples),
        e_eval.get("thresholdGate", {}).get("passedCount"), e_eval.get("thresholdGate", {}).get("total"),
        e_eval.get("section311Gate", {}).get("passedCount"), e_eval.get("section311Gate", {}).get("total"),
        ",".join(stored_resid_ids)))
    print("[studio-ai23-eval] note: %s；CI 不调用模型/浏览器/网络，真实渲染重跑由 AI-21/22 runner 负责" % pixel_note)
    return 0


def main() -> int:
    root = repo_root()
    ap = argparse.ArgumentParser(description="STUDIO-AI-23 视觉保真度评测与迭代门禁")
    ap.add_argument("--live", action="store_true", help="消费真实视觉评测产物并做独立像素复算，写出全部证据")
    ap.add_argument("--verify", action="store_true", help="CI 确定性门禁（不调用模型/浏览器/网络）")
    ap.add_argument("--out-dir", default=OUT_REL, help="证据输出目录（默认 %s）" % OUT_REL)
    args = ap.parse_args()
    out_dir = (root / args.out_dir) if not os.path.isabs(args.out_dir) else Path(args.out_dir)
    if args.verify:
        return verify(root, out_dir)
    if not args.live:
        ap.print_help()
        return 2
    try:
        report = run_evaluation(root, out_dir, write=True)
    except EvalError as exc:
        print("[studio-ai23-eval] FAIL: %s" % exc)
        return 1
    print("[studio-ai23-eval] status=%s verdict=%s samples=%d contractChecks=%d/%d section311=%d/%d artifactReproducible=%s/%s" % (
        report["status"], report["gateVerdict"], report["sampleCount"],
        report["thresholdGate"]["passedCount"], report["thresholdGate"]["total"],
        report["section311Gate"]["passedCount"], report["section311Gate"]["total"],
        report["artifactGate"]["reproducibleSamples"], report["artifactGate"]["recomputedSamples"]))
    for p in report["problems"]:
        print("[studio-ai23-eval]   problem: %s" % p)
    print("[studio-ai23-eval] written: %s" % out_dir)
    return 0 if report["status"] in ("passed", "PASS_WITH_LIMITATIONS") else 1


if __name__ == "__main__":
    sys.exit(main())
