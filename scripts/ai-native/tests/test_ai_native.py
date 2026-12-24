"""Self-tests for the AI-native executable spec gates."""
from __future__ import annotations

import shutil
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve()
sys.path.insert(0, str(HERE.parents[1]))

from common import dump_json, load_json, repo_root, validate_schema  # noqa: E402
from coverage import compute_coverage  # noqa: E402
from half_done_scan import scan_paths  # noqa: E402
from inventory import build_inventory  # noqa: E402
from new_feature import generate_feature  # noqa: E402
from spec_lint import lint_spec  # noqa: E402
from verify import verify_task  # noqa: E402


class SpecLintTests(unittest.TestCase):
    def test_repository_spec_pack_passes(self) -> None:
        result = lint_spec(repo_root() / "spec")
        self.assertTrue(result["ok"], result["errors"])
        self.assertGreaterEqual(result["counts"]["actions"], 3)
        self.assertGreaterEqual(result["counts"]["features"], 1)

    def test_validator_rejects_missing_and_extra_fields(self) -> None:
        schema = load_json(repo_root() / "spec" / "schema" / "feature-record.schema.json")
        self.assertEqual(len(validate_schema({}, schema)), len(schema["required"]))
        bad = {
            "feature_id": "X", "domain": "D0", "name": "x", "priority": "P0",
            "classic_hci": {}, "ai_native": {}, "object_types": [], "actions": [],
            "events": [], "policies": [], "tasks": [], "parity_cases": [],
            "owner": "x", "status": "todo", "extra": True,
        }
        self.assertTrue(any("extra" in e for e in validate_schema(bad, schema)))


class InventoryTests(unittest.TestCase):
    def test_scans_controller_permissions_and_tables(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            api = root / "flowengine-demo-api" / "src" / "main" / "java" / "demo"
            api.mkdir(parents=True)
            (api / "DemoController.java").write_text(
                '@RestController\n@RequestMapping("/demo")\npublic class DemoController {\n'
                '  @PostMapping("/create")\n  @SaCheckPermission("demo:add")\n  public void create() {}\n}\n',
                encoding="utf-8",
            )
            mig = root / "script" / "ddl" / "postgresql" / "migrations"
            mig.mkdir(parents=True)
            (mig / "V20260101_01__demo.sql").write_text("CREATE TABLE IF NOT EXISTS demo_item (id bigint);", encoding="utf-8")
            inventory = build_inventory(root, root / "missing-web")
            self.assertIn("POST /demo/create", inventory["endpoints"])
            self.assertIn("demo:add", inventory["permissions"])
            self.assertIn("demo_item", inventory["tables"])


class CoverageTests(unittest.TestCase):
    def test_golden_slice_is_covered(self) -> None:
        report = compute_coverage(repo_root())
        self.assertTrue(report["ok"], report["lintErrors"])
        self.assertGreaterEqual(report["features"]["core"], 3)
        self.assertEqual(report["aiNative"]["score"], 100.0)
        self.assertEqual(report["permissionRegistry"]["unmapped"], 0)
        self.assertGreater(report["permissionRegistry"]["policyBound"], 0)


class HalfDoneTests(unittest.TestCase):
    def test_flags_todo_mock_and_clean_files(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            bad = root / "Bad.java"
            good = root / "Good.java"
            bad.write_text("class Bad { // TODO finish\nObject mockData = null;\n", encoding="utf-8")
            good.write_text("class Good { int add(int a, int b) { return a + b; } }\n", encoding="utf-8")
            self.assertGreaterEqual(len(scan_paths(root, [bad])), 2)
            self.assertEqual(scan_paths(root, [good]), [])


class GeneratorTests(unittest.TestCase):
    def test_generated_feature_passes_lint_and_updates_registry(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            spec_root = root / "spec"
            shutil.copytree(repo_root() / "spec" / "schema", spec_root / "schema")
            (spec_root / "features").mkdir(parents=True)
            for semantic in ("metrics", "glossary", "rules"):
                (spec_root / "ontology" / semantic).mkdir(parents=True, exist_ok=True)
            dump_json(spec_root / "features" / "registry.json", [])
            written = generate_feature(
                feature_id="DEMO-FEATURE", domain="D5", name="演示功能", object_type="DemoFeature",
                route="/demo/feature", component="src/views/demo/index.vue",
                permissions=["demo:feature:add"], owner="demo-team",
                spec_root=spec_root, parity_root=root / "ui-parity", tasks=["D5-00-00"],
            )
            self.assertGreaterEqual(len(written), 8)
            result = lint_spec(spec_root)
            self.assertTrue(result["ok"], result["errors"])
            registry = load_json(spec_root / "features" / "registry.json")
            self.assertEqual(registry[0]["feature_id"], "DEMO-FEATURE")


class VerifyTests(unittest.TestCase):
    def test_gs03_profile_passes(self) -> None:
        summary = verify_task("GS-03", write_evidence=False)
        self.assertEqual(summary["status"], "passed", summary)

    def test_d10_09_profile_passes(self) -> None:
        summary = verify_task("D10-09-01", write_evidence=False)
        self.assertEqual(summary["status"], "passed", summary)


if __name__ == "__main__":
    unittest.main(verbosity=2)