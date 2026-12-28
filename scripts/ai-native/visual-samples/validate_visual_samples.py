#!/usr/bin/env python3
"""STUDIO-AI-24 visual sample set validator (stdlib only).

Validates spec/studio/visual-samples/{index.json,fixtures.json,assets/**}:
  - sample count >= 20; 12 canonical page archetypes fully covered by prototype samples;
  - chart samples (>= 2, chartTypes within the 12-type chart whitelist);
  - URL samples (>= 4, sourceUrl + license present);
  - per-sample required fields, asset existence + sha256 + PNG 1440x900 for captured;
  - license/source non-empty; no unmasked personal sensitive data; no external hotlink in assets;
  - fixtures completeness: viewport 1440x900, DPR 1, animations disabled, font policy,
    screenshot wait conditions, metric definitions + thresholds matching plan §3.1.1 / §4.9.

Usage (repo root):
    py scripts/ai-native/visual-samples/validate_visual_samples.py
        [--spec-dir spec/studio/visual-samples] [--out evidence/STUDIO-AI-24/samples-summary.json]

Exit code: 0 pass, 1 fail. JSON summary is printed to stdout and optionally written to --out.
"""

from __future__ import annotations

import argparse
import datetime as _dt
import hashlib
import json
import re
import struct
import sys
from pathlib import Path
from typing import Any

REPO_ROOT = Path(__file__).resolve().parents[3]
DEFAULT_SPEC_DIR = REPO_ROOT / "spec" / "studio" / "visual-samples"

CANONICAL_ARCHETYPES = [
    "login",
    "workbench",
    "dashboard",
    "crud-list",
    "tree-table",
    "detail",
    "form",
    "approval",
    "calendar",
    "kanban",
    "report",
    "settings",
]
CHART_TYPES = [
    "line",
    "bar",
    "pie",
    "area",
    "scatter",
    "radar",
    "gauge",
    "funnel",
    "heatmap",
    "treemap",
    "sankey",
    "graph",
]
REQUIRED_SAMPLE_FIELDS = [
    "id",
    "name",
    "archetype",
    "source",
    "sourceType",
    "license",
    "viewport",
    "expectedComponents",
    "expectedTexts",
    "fixtureRef",
    "assetPath",
    "captureStatus",
    "notes",
]
KINDS = {"prototype", "chart", "url"}
CAPTURE_STATUSES = {"captured", "pending", "placeholder"}
VIEWPORT = {"width": 1440, "height": 900}

# §3.1.1 thresholds (初版目标，P4 实测固化) keyed by fixture kind.
EXPECTED_THRESHOLDS: dict[str, dict[str, float]] = {
    "prototype": {
        "componentMappingCoverage": 0.85,
        "textAccuracy": 0.95,
        "chartRecognition": 0.90,
        "blockStructureConsistency": 0.90,
        "ssim": 0.80,
        "manualAcceptance": 0.85,
    },
    "chart": {
        "componentMappingCoverage": 0.85,
        "textAccuracy": 0.95,
        "chartRecognition": 0.90,
        "blockStructureConsistency": 0.90,
        "ssim": 0.80,
        "manualAcceptance": 0.85,
    },
    "url": {
        "componentMappingCoverage": 0.90,
        "textAccuracy": 0.98,
        "chartRecognition": 0.90,
        "blockStructureConsistency": 0.92,
        "ssim": 0.85,
        "manualAcceptance": 0.85,
        "interactiveElementMapping": 0.90,
    },
}
DIFF_MAX_ROUNDS = 3
DIFF_CONVERGENCE_RATE = 0.85

PHONE_RE = re.compile(r"(?<!\d)1[3-9]\d{9}(?!\d)")
IDCARD_RE = re.compile(r"(?<!\d)[1-9]\d{5}(?:19|20)\d{2}(?:0[1-9]|1[0-2])(?:0[1-9]|[12]\d|3[01])\d{3}[\dXx](?!\d)")


class Report:
    def __init__(self) -> None:
        self.errors: list[str] = []
        self.warnings: list[str] = []
        self.checks: list[dict[str, Any]] = []

    def check(self, check_id: str, passed: bool, detail: str = "") -> bool:
        self.checks.append({"id": check_id, "passed": bool(passed), "detail": detail})
        if not passed:
            self.errors.append(f"{check_id}: {detail}")
        return passed

    def warn(self, message: str) -> None:
        self.warnings.append(message)


def load_json(path: Path, report: Report) -> Any:
    if not path.exists():
        report.check(f"file.{path.name}.exists", False, f"missing file: {path}")
        return None
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except Exception as exc:  # noqa: BLE001
        report.check(f"file.{path.name}.json", False, f"invalid JSON: {exc}")
        return None


def non_empty_str(value: Any) -> bool:
    return isinstance(value, str) and bool(value.strip())


def non_empty_str_list(value: Any) -> bool:
    return isinstance(value, list) and len(value) > 0 and all(isinstance(v, str) and v.strip() for v in value)


def viewport_ok(value: Any) -> bool:
    return (
        isinstance(value, dict)
        and value.get("width") == VIEWPORT["width"]
        and value.get("height") == VIEWPORT["height"]
    )


def png_dims(data: bytes) -> tuple[int, int] | None:
    if len(data) < 24 or data[:8] != b"\x89PNG\r\n\x1a\n":
        return None
    width, height = struct.unpack(">II", data[16:24])
    return int(width), int(height)


def scan_pii(value: Any, path: str, hits: list[str]) -> None:
    if isinstance(value, str):
        if PHONE_RE.search(value):
            hits.append(f"{path}: unmasked phone-like digits")
        if IDCARD_RE.search(value):
            hits.append(f"{path}: unmasked ID-card-like digits")
    elif isinstance(value, list):
        for i, item in enumerate(value):
            scan_pii(item, f"{path}[{i}]", hits)
    elif isinstance(value, dict):
        for k, v in value.items():
            scan_pii(v, f"{path}.{k}", hits)


def validate_fixtures(fixtures_doc: Any, report: Report, referenced_fixture_ids: set[str]) -> dict[str, Any]:
    info: dict[str, Any] = {
        "file": "fixtures.json",
        "fixtureSetVersion": None,
        "count": 0,
        "ids": [],
        "assignment": {},
        "complete": False,
        "checks": [],
    }
    if not isinstance(fixtures_doc, dict):
        report.check("fixtures.shape", False, "fixtures.json must be an object")
        return info

    report.check(
        "fixtures.schemaVersion",
        fixtures_doc.get("schemaVersion") == "studio.visual-fixtures/v1",
        f"schemaVersion={fixtures_doc.get('schemaVersion')!r}",
    )
    info["fixtureSetVersion"] = fixtures_doc.get("fixtureSetVersion")
    report.check("fixtures.fixtureSetVersion", non_empty_str(fixtures_doc.get("fixtureSetVersion")), "fixtureSetVersion required")

    assignment = fixtures_doc.get("fixtureAssignment")
    report.check("fixtures.fixtureAssignment", isinstance(assignment, dict) and all(k in assignment for k in KINDS), "fixtureAssignment must map prototype/chart/url")
    info["assignment"] = assignment if isinstance(assignment, dict) else {}

    plan_ref = fixtures_doc.get("planRef")
    plan_sections = plan_ref.get("metricSections", []) if isinstance(plan_ref, dict) else []
    report.check(
        "fixtures.planRef.sections",
        isinstance(plan_sections, list) and any("3.1.1" in s for s in plan_sections) and any("4.9" in s for s in plan_sections),
        f"planRef.metricSections must reference §3.1.1 and §4.9 (got {plan_sections!r})",
    )

    fixtures = fixtures_doc.get("fixtures")
    if not isinstance(fixtures, dict) or not fixtures:
        report.check("fixtures.fixtures", False, "fixtures map required")
        return info

    info["ids"] = sorted(fixtures.keys())
    info["count"] = len(fixtures)

    all_ok = True
    for fid, fx in fixtures.items():
        prefix = f"fixtures.{fid}"
        if not isinstance(fx, dict):
            all_ok &= report.check(f"{prefix}.shape", False, "fixture must be an object")
            continue
        applies_to = fx.get("appliesTo")
        ok = True
        ok &= report.check(f"{prefix}.id", fx.get("id") == fid, f"id mismatch: {fx.get('id')!r}")
        ok &= report.check(f"{prefix}.appliesTo", isinstance(applies_to, list) and len(applies_to) > 0 and all(k in KINDS for k in applies_to), f"appliesTo={applies_to!r}")
        ok &= report.check(f"{prefix}.viewport", viewport_ok(fx.get("viewport")), f"viewport must be 1440x900 (got {fx.get('viewport')!r})")
        ok &= report.check(f"{prefix}.deviceScaleFactor", fx.get("deviceScaleFactor") == 1, f"deviceScaleFactor must be 1 (got {fx.get('deviceScaleFactor')!r})")

        anim = fx.get("animations")
        ok &= report.check(
            f"{prefix}.animations",
            isinstance(anim, dict) and anim.get("mode") == "disabled" and non_empty_str(anim.get("injectCss")),
            "animations.mode must be 'disabled' with injectCss",
        )
        ok &= report.check(
            f"{prefix}.reducedMotion",
            fx.get("reducedMotion") == "reduce",
            f"reducedMotion must be 'reduce' (got {fx.get('reducedMotion')!r})",
        )

        font = fx.get("fontPolicy")
        ok &= report.check(
            f"{prefix}.fontPolicy",
            isinstance(font, dict)
            and non_empty_str(font.get("strategy"))
            and non_empty_str(font.get("waitExpression"))
            and isinstance(font.get("fallbackStack"), list)
            and len(font.get("fallbackStack", [])) > 0,
            "fontPolicy requires strategy/waitExpression/fallbackStack",
        )
        if isinstance(font, dict):
            ok &= report.check(
                f"{prefix}.fontPolicy.wait",
                "fonts.ready" in str(font.get("waitExpression", "")),
                "fontPolicy.waitExpression must wait for document.fonts.ready (§4.9)",
            )

        wait = fx.get("screenshotWait")
        conds = wait.get("conditions") if isinstance(wait, dict) else None
        ok &= report.check(
            f"{prefix}.screenshotWait",
            isinstance(wait, dict)
            and isinstance(conds, list)
            and any("document.fonts.ready" in str(c) for c in conds)
            and isinstance(wait.get("navigationTimeoutMs"), (int, float))
            and wait.get("navigationTimeoutMs", 0) > 0,
            "screenshotWait requires conditions incl. document.fonts.ready and navigationTimeoutMs",
        )

        shot = fx.get("screenshot")
        ok &= report.check(
            f"{prefix}.screenshot",
            isinstance(shot, dict)
            and shot.get("type") == "png"
            and shot.get("fullPage") is False
            and viewport_ok(shot.get("viewportClip")),
            "screenshot must be png, fullPage=false, viewportClip 1440x900",
        )

        metrics = fx.get("metrics")
        if not isinstance(metrics, dict):
            ok &= report.check(f"{prefix}.metrics", False, "metrics object required")
        else:
            src_ref = metrics.get("sourceRef")
            src_sections = src_ref.get("sections", []) if isinstance(src_ref, dict) else []
            ok &= report.check(
                f"{prefix}.metrics.sourceRef",
                isinstance(src_sections, list)
                and any("3.1.1" in str(s) for s in src_sections)
                and any("4.9" in str(s) for s in src_sections),
                f"metrics.sourceRef.sections must include §3.1.1 and §4.9 (got {src_sections!r})",
            )
            kinds = [k for k in (applies_to or []) if k in EXPECTED_THRESHOLDS]
            for kind in kinds:
                expected = EXPECTED_THRESHOLDS[kind]
                for metric_name, threshold in expected.items():
                    m = metrics.get(metric_name)
                    good = (
                        isinstance(m, dict)
                        and m.get("operator") in (">=", ">")
                        and isinstance(m.get("threshold"), (int, float))
                        and abs(float(m["threshold"]) - threshold) < 1e-9
                    )
                    ok &= report.check(
                        f"{prefix}.metrics.{kind}.{metric_name}",
                        good,
                        f"expected >={threshold} per §3.1.1 (got {m!r})",
                    )
            diff = metrics.get("diffIterations")
            ok &= report.check(
                f"{prefix}.metrics.diffIterations",
                isinstance(diff, dict)
                and diff.get("maxRounds") == DIFF_MAX_ROUNDS
                and isinstance(diff.get("threshold"), (int, float))
                and abs(float(diff["threshold"]) - DIFF_CONVERGENCE_RATE) < 1e-9,
                f"diffIterations must be maxRounds=3 and convergence threshold=0.85 (got {diff!r})",
            )
        info["checks"].append({"fixtureId": fid, "passed": bool(ok)})
        all_ok &= bool(ok)

    # referenced fixture ids must exist, and assignment targets must exist
    missing_refs = sorted(referenced_fixture_ids - set(fixtures.keys()))
    report.check("fixtures.referenced_exist", not missing_refs, f"unknown fixtureRef(s): {missing_refs}")

    if isinstance(assignment, dict):
        bad_assign = [f"{k}->{v}" for k, v in assignment.items() if v not in fixtures]
        report.check("fixtures.assignment_targets_exist", not bad_assign, f"fixtureAssignment targets missing: {bad_assign}")

    info["complete"] = bool(all_ok and not missing_refs)
    return info


def main() -> int:
    parser = argparse.ArgumentParser(description="Validate STUDIO-AI-24 visual samples")
    parser.add_argument("--spec-dir", default=str(DEFAULT_SPEC_DIR))
    parser.add_argument("--out", default=None, help="optional path to write summary JSON")
    args = parser.parse_args()

    if hasattr(sys.stdout, "reconfigure"):
        try:
            sys.stdout.reconfigure(encoding="utf-8", errors="replace")
        except Exception:  # noqa: BLE001
            pass

    spec_dir = Path(args.spec_dir).resolve()
    report = Report()

    def finish() -> int:
        passed = not report.errors
        summary = {
            "taskId": "STUDIO-AI-24",
            "validator": "scripts/ai-native/visual-samples/validate_visual_samples.py",
            "validatedAt": _dt.datetime.now(_dt.timezone.utc).astimezone().isoformat(timespec="seconds"),
            "specDir": str(spec_dir.relative_to(REPO_ROOT)).replace("\\", "/") if spec_dir.is_relative_to(REPO_ROOT) else str(spec_dir),
            "passed": passed,
            "exitCode": 0 if passed else 1,
            "errors": report.errors,
            "warnings": report.warnings,
            "checks": report.checks,
            "stats": stats,
            "fixtures": fixtures_info,
        }
        text = json.dumps(summary, ensure_ascii=False, indent=2)
        print(text)
        if args.out:
            out_path = Path(args.out)
            if not out_path.is_absolute():
                out_path = REPO_ROOT / out_path
            out_path.parent.mkdir(parents=True, exist_ok=True)
            out_path.write_text(text + "\n", encoding="utf-8")
        return 0 if passed else 1

    stats: dict[str, Any] = {}
    fixtures_info: dict[str, Any] = {}

    index_doc = load_json(spec_dir / "index.json", report)
    fixtures_doc = load_json(spec_dir / "fixtures.json", report)
    if index_doc is None or fixtures_doc is None:
        return finish()

    report.check("index.schemaVersion", index_doc.get("schemaVersion") == "studio.visual-samples/v1", f"schemaVersion={index_doc.get('schemaVersion')!r}")
    report.check("index.fixturesRef", index_doc.get("fixturesRef") == "fixtures.json", f"fixturesRef={index_doc.get('fixturesRef')!r}")
    report.check("index.planRef.task", "STUDIO-AI-24" in json.dumps(index_doc.get("planRef", {}), ensure_ascii=False), "planRef must mention STUDIO-AI-24")

    samples = index_doc.get("samples")
    if not isinstance(samples, list):
        report.check("index.samples", False, "samples must be a list")
        return finish()

    report.check("samples.count>=20", len(samples) >= 20, f"total samples={len(samples)} (need >=20)")

    seen_ids: set[str] = set()
    by_kind: dict[str, int] = {}
    by_archetype: dict[str, int] = {}
    by_source_type: dict[str, int] = {}
    capture_counts: dict[str, int] = {}
    asset_type_counts: dict[str, int] = {}
    licenses: list[str] = []
    referenced_fixture_ids: set[str] = set()
    total_asset_bytes = 0
    pii_hits: list[str] = []
    prototype_archetypes: set[str] = set()
    chart_sample_ids: list[str] = []
    url_sample_ids: list[str] = []
    url_captured = 0
    pending_ids: list[str] = []

    for i, sample in enumerate(samples):
        sid = sample.get("id") if isinstance(sample, dict) else None
        label = sid if non_empty_str(sid) else f"samples[{i}]"
        if not isinstance(sample, dict):
            report.check(f"sample.{label}.shape", False, "sample must be an object")
            continue

        # required fields
        missing = [f for f in REQUIRED_SAMPLE_FIELDS if f not in sample]
        report.check(f"sample.{label}.fields", not missing, f"missing fields: {missing}")

        id_ok = non_empty_str(sid) and re.fullmatch(r"[a-z0-9][a-z0-9-]*", sid or "") is not None
        report.check(f"sample.{label}.id", id_ok, f"invalid id: {sid!r}")
        if non_empty_str(sid):
            report.check(f"sample.{label}.id.unique", sid not in seen_ids, f"duplicate sample id: {sid}")
            seen_ids.add(sid)

        report.check(f"sample.{label}.name", non_empty_str(sample.get("name")), "name required")
        report.check(f"sample.{label}.source", non_empty_str(sample.get("source")), "source required")
        license_value = sample.get("license")
        report.check(
            f"sample.{label}.license",
            non_empty_str(license_value) and str(license_value).strip().lower() not in {"unknown", "tbd", "none", "n/a"},
            f"license must be explicit (got {license_value!r})",
        )
        if non_empty_str(license_value):
            licenses.append(str(license_value).strip())
        report.check(f"sample.{label}.notes", non_empty_str(sample.get("notes")), "notes required")

        kind = sample.get("kind")
        source_type = sample.get("sourceType")
        report.check(f"sample.{label}.kind", kind in KINDS, f"kind must be in {sorted(KINDS)} (got {kind!r})")
        report.check(f"sample.{label}.sourceType", source_type in KINDS, f"sourceType must be in {sorted(KINDS)} (got {source_type!r})")
        report.check(f"sample.{label}.kind.sourceType", kind == source_type, f"kind({kind}) must equal sourceType({source_type})")
        if kind in KINDS:
            by_kind[kind] = by_kind.get(kind, 0) + 1
        if source_type in KINDS:
            by_source_type[source_type] = by_source_type.get(source_type, 0) + 1

        archetype = sample.get("archetype")
        report.check(f"sample.{label}.archetype", non_empty_str(archetype), "archetype required")
        if non_empty_str(archetype):
            by_archetype[archetype] = by_archetype.get(archetype, 0) + 1

        report.check(f"sample.{label}.viewport", viewport_ok(sample.get("viewport")), f"viewport must be 1440x900 (got {sample.get('viewport')!r})")
        report.check(f"sample.{label}.expectedComponents", non_empty_str_list(sample.get("expectedComponents")), "expectedComponents must be a non-empty string list")
        report.check(f"sample.{label}.expectedTexts", non_empty_str_list(sample.get("expectedTexts")), "expectedTexts must be a non-empty string list")

        fixture_ref = sample.get("fixtureRef")
        report.check(f"sample.{label}.fixtureRef", non_empty_str(fixture_ref), "fixtureRef required")
        if non_empty_str(fixture_ref):
            referenced_fixture_ids.add(fixture_ref)

        if kind == "prototype":
            if archetype in CANONICAL_ARCHETYPES:
                prototype_archetypes.add(archetype)
            report.check(f"sample.{label}.prototypeArchetype", archetype in CANONICAL_ARCHETYPES, f"prototype archetype must be one of 12 canonical ids (got {archetype!r})")

        if kind == "chart":
            chart_sample_ids.append(label)
            chart_types = sample.get("expectedChartTypes")
            report.check(
                f"sample.{label}.expectedChartTypes",
                isinstance(chart_types, list)
                and len(chart_types) > 0
                and all(t in CHART_TYPES for t in chart_types),
                f"chart samples need non-empty expectedChartTypes within 12 chartTypes (got {chart_types!r})",
            )

        if kind == "url":
            url_sample_ids.append(label)
            src_url = sample.get("sourceUrl")
            report.check(
                f"sample.{label}.sourceUrl",
                non_empty_str(src_url) and re.match(r"^https?://[^\s]+$", src_url or "") is not None,
                f"url sample requires http(s) sourceUrl (got {src_url!r})",
            )
            report.check(f"sample.{label}.urlLicense", non_empty_str(license_value), "url sample requires license/usage note")
            if sample.get("captureStatus") == "captured":
                url_captured += 1

        # asset checks
        capture_status = sample.get("captureStatus")
        report.check(f"sample.{label}.captureStatus", capture_status in CAPTURE_STATUSES, f"captureStatus must be in {sorted(CAPTURE_STATUSES)} (got {capture_status!r})")
        if capture_status in CAPTURE_STATUSES:
            capture_counts[capture_status] = capture_counts.get(capture_status, 0) + 1
        asset_type_value = sample.get("assetType")
        if non_empty_str(asset_type_value):
            asset_type_counts[asset_type_value] = asset_type_counts.get(asset_type_value, 0) + 1
        if capture_status != "captured":
            pending_ids.append(label)

        asset_path = sample.get("assetPath")
        asset_ok = non_empty_str(asset_path) and not asset_path.startswith("/") and ".." not in asset_path and asset_path.startswith("assets/")
        report.check(f"sample.{label}.assetPath.shape", asset_ok, f"assetPath must be a relative path under assets/ (got {asset_path!r})")
        if asset_ok:
            asset_abs = (spec_dir / asset_path).resolve()
            report.check(f"sample.{label}.assetPath.inside", asset_abs.is_relative_to((spec_dir / "assets").resolve()), f"asset escapes assets dir: {asset_path}")
            if asset_abs.exists() and asset_abs.is_file():
                data = asset_abs.read_bytes()
                total_asset_bytes += len(data)
                report.check(f"sample.{label}.asset.nonempty", len(data) > 0, "asset file is empty")
                declared_sha = sample.get("assetSha256")
                if non_empty_str(declared_sha):
                    actual_sha = hashlib.sha256(data).hexdigest()
                    report.check(f"sample.{label}.asset.sha256", actual_sha == declared_sha, f"sha256 mismatch: index={declared_sha} actual={actual_sha}")
                else:
                    report.warn(f"sample.{label}: assetSha256 missing in index")
                asset_type = sample.get("assetType")
                if capture_status == "captured":
                    report.check(f"sample.{label}.assetType", asset_type == "screenshot-png", f"captured sample must have assetType=screenshot-png (got {asset_type!r})")
                    dims = png_dims(data)
                    report.check(f"sample.{label}.asset.png", dims is not None, "captured asset is not a valid PNG")
                    if dims is not None:
                        report.check(
                            f"sample.{label}.asset.dimensions",
                            dims == (VIEWPORT["width"], VIEWPORT["height"]),
                            f"PNG must be 1440x900 (got {dims[0]}x{dims[1]})",
                        )
                    report.check(f"sample.{label}.asset.size", len(data) >= 2000, f"captured PNG suspiciously small ({len(data)} bytes)")
                else:
                    report.check(
                        f"sample.{label}.assetType",
                        asset_type in {"placeholder-svg", "placeholder-png"},
                        f"pending sample must use placeholder assetType (got {asset_type!r})",
                    )
                    if asset_type == "placeholder-svg":
                        text = data.decode("utf-8", errors="ignore")
                        report.check(f"sample.{label}.asset.svg", "<svg" in text and "</svg>" in text, "placeholder SVG must contain <svg> root")
                        report.check(
                            f"sample.{label}.asset.no_hotlink",
                            "href=\"http" not in text and "href='http" not in text and "<script" not in text.lower(),
                            "placeholder SVG must not contain external hotlinks/scripts",
                        )
                        report.check(
                            f"sample.{label}.asset.mentions_id",
                            (sid or "") in text,
                            "placeholder SVG should embed the sample id",
                        )
            else:
                report.check(f"sample.{label}.asset.exists", False, f"asset file missing: {asset_path}")

        # sensitive data scan
        scan_pii(sample, f"samples[{i}]", pii_hits)

    # prototype archetype coverage
    coverage = {a: (a in prototype_archetypes) for a in CANONICAL_ARCHETYPES}
    missing_archetypes = [a for a, ok in coverage.items() if not ok]
    report.check(
        "coverage.12prototypes",
        not missing_archetypes,
        f"missing prototype archetypes: {missing_archetypes}" if missing_archetypes else "12/12 archetypes covered by prototype samples",
    )
    report.check("samples.chart>=2", len(chart_sample_ids) >= 2, f"chart samples={len(chart_sample_ids)} (need >=2, e.g. 4)")
    report.check("samples.url>=4", len(url_sample_ids) >= 4, f"url samples={len(url_sample_ids)} (need >=4, e.g. 8)")
    report.check("samples.pii", not pii_hits, f"unmasked personal-sensitive data found: {pii_hits[:5]}")

    # fixtures validation
    fixtures_info = validate_fixtures(fixtures_doc, report, referenced_fixture_ids)
    report.check("fixtures.complete", bool(fixtures_info.get("complete")), "fixtures completeness check failed")

    # fixture assignment must match sample kinds (when declared)
    assignment = fixtures_info.get("assignment") or {}
    mismatched_assignment = 0
    for sample in samples:
        if not isinstance(sample, dict):
            continue
        k = sample.get("kind")
        if k in assignment and sample.get("fixtureRef") != assignment[k]:
            mismatched_assignment += 1
    report.check(
        "fixtures.assignment.consistent",
        mismatched_assignment == 0,
        f"{mismatched_assignment} sample(s) fixtureRef differ from fixtureAssignment[kind]",
    )

    # counts consistency against index.json (if declared)
    total = len(samples)
    stats = {
        "totalSamples": total,
        "byKind": by_kind,
        "byArchetype": by_archetype,
        "bySourceType": by_source_type,
        "captureStatus": capture_counts,
        "assetType": asset_type_counts,
        "totalAssetBytes": total_asset_bytes,
        "capturedSamples": capture_counts.get("captured", 0),
        "nonCapturedSamples": total - capture_counts.get("captured", 0),
        "pendingOrPlaceholderSampleIds": pending_ids,
        "prototypeArchetypeCoverage": coverage,
        "allPrototypeArchetypesCovered": not missing_archetypes,
        "prototypeSamples": by_kind.get("prototype", 0),
        "chartSamples": by_kind.get("chart", 0),
        "urlSamples": by_kind.get("url", 0),
        "urlSamplesCaptured": url_captured,
        "uniqueLicenses": sorted(set(licenses)),
        "fixtureRefsUsed": sorted(referenced_fixture_ids),
    }

    declared_counts = index_doc.get("counts") if isinstance(index_doc.get("counts"), dict) else {}
    if declared_counts:
        report.check("index.counts.total", declared_counts.get("total") == total, f"index counts.total={declared_counts.get('total')} vs actual={total}")
        report.check("index.counts.byKind", declared_counts.get("byKind") == by_kind, f"index counts.byKind mismatch: {declared_counts.get('byKind')} vs {by_kind}")
        report.check(
            "index.counts.captureStatus",
            declared_counts.get("captureStatus") == capture_counts,
            f"index counts.captureStatus mismatch: {declared_counts.get('captureStatus')} vs {capture_counts}",
        )
        report.check(
            "index.counts.byArchetype",
            declared_counts.get("byArchetype") == by_archetype,
            f"index counts.byArchetype mismatch: {declared_counts.get('byArchetype')} vs {by_archetype}",
        )
    declared_cov = index_doc.get("coverage") if isinstance(index_doc.get("coverage"), dict) else {}
    if declared_cov:
        report.check(
            "index.coverage.allPrototypeArchetypesCovered",
            declared_cov.get("allPrototypeArchetypesCovered") is True and not missing_archetypes,
            f"index coverage={declared_cov.get('allPrototypeArchetypesCovered')!r}, missing={missing_archetypes}",
        )
        report.check(
            "index.coverage.prototypeArchetypeCoverage",
            declared_cov.get("prototypeArchetypeCoverage") == coverage,
            "index coverage.prototypeArchetypeCoverage mismatch",
        )

    return finish()


if __name__ == "__main__":
    sys.exit(main())
