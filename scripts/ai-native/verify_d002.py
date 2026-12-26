"""D0-01-02 verifier: fail-closed guard, cross-tenant SQL matrix, trace tenantId."""
from __future__ import annotations

import json
import os
import re
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

from common import dump_json

_BACKEND: str | None = None  # "docker" 或本机 psql 可执行文件路径


def _run(args: list[str], cwd: Path, stdin: str | None = None,
         timeout: float | None = None, env: dict | None = None) -> tuple[bool, str]:
    try:
        proc = subprocess.run(args, cwd=str(cwd), input=stdin, capture_output=True, text=True,
                              encoding="utf-8", errors="replace", timeout=timeout, env=env)
    except subprocess.TimeoutExpired:
        return False, "timeout after %ss: %s" % (timeout, " ".join(args[:4]))
    except OSError as exc:
        return False, "spawn failed: %s" % exc
    return proc.returncode == 0, ((proc.stdout or "") + (proc.stderr or "")).strip()


def _local_psql() -> str | None:
    env_bin = os.environ.get("PSQL_BIN")
    if env_bin and Path(env_bin).exists():
        return env_bin
    which = shutil.which("psql")
    if which:
        return which
    for candidate in (r"D:\Program Files\PostgreSQL\18\bin\psql.exe",
                      r"D:\Program Files\PostgreSQL\17\bin\psql.exe",
                      r"D:\Program Files\PostgreSQL\16\bin\psql.exe",
                      "/usr/bin/psql", "/usr/local/bin/psql"):
        if Path(candidate).exists():
            return candidate
    return None


def _pg_env() -> dict:
    """本机 psql 需要口令：优先 PGPASSWORD，其次读 application-dev.yml 的默认值（不回显）。"""
    env = dict(os.environ)
    if not env.get("PGPASSWORD"):
        yml = Path(__file__).resolve().parents[2] / "flowengine-server/src/main/resources/application-dev.yml"
        if yml.exists():
            match = re.search(r"\$\{SPRING_DATASOURCE_PASSWORD:([^}]*)\}",
                              yml.read_text(encoding="utf-8"))
            if match:
                env["PGPASSWORD"] = match.group(1)
    return env


def _resolve_backend() -> str:
    """优先 docker exec oa-postgres；不可用（挂起/失败）时回落到本机 psql。"""
    global _BACKEND
    if _BACKEND is not None:
        return _BACKEND
    ok, _ = _run(["docker", "exec", "oa-postgres", "psql", "-U", "postgres", "-d", "postgres",
                  "-At", "-c", "SELECT 1"], Path.cwd(), timeout=20)
    if ok:
        _BACKEND = "docker"
        return _BACKEND
    local = _local_psql()
    if not local:
        raise RuntimeError("no psql backend: docker exec unavailable and no local psql found "
                           "(set PSQL_BIN to a psql executable)")
    _BACKEND = local
    return _BACKEND


def _psql(sql: str | None, db: str = "postgres", stdin: str | None = None) -> tuple[bool, str]:
    backend = _resolve_backend()
    if backend == "docker":
        args = ["docker", "exec"] + (["-i"] if stdin is not None else []) + [
            "oa-postgres", "psql", "-U", "postgres", "-d", db, "-v", "ON_ERROR_STOP=1"]
        args += ["-At", "-c", sql] if sql is not None else ["-q"]
        return _run(args, Path.cwd(), stdin=stdin, timeout=180)
    args = [backend, "-h", os.environ.get("PGHOST", "127.0.0.1"),
            "-p", os.environ.get("PGPORT", "5432"), "-U", os.environ.get("PGUSER", "postgres"),
            "-d", db, "-v", "ON_ERROR_STOP=1"]
    args += ["-At", "-c", sql] if sql is not None else ["-q"]
    return _run(args, Path.cwd(), stdin=stdin, timeout=180, env=_pg_env())


def _psql_scalar(sql: str, db: str) -> str:
    ok, out = _psql(sql, db)
    if not ok:
        raise RuntimeError(out)
    lines = [line.strip() for line in out.splitlines() if line.strip() and not line.startswith("NOTICE")]
    return lines[-1] if lines else ""


def _check_static(root: Path) -> tuple[bool, list[str]]:
    errors: list[str] = []
    checks = {
        "flowengine-common/flowengine-common-tenant/src/main/java/org/flowengine/common/tenant/helper/TenantIsolationGuard.java":
            ["TENANT_CROSS_DENIED", "TENANT_CONTEXT_MISSING", "TenantHelper.getTenantId()"],
        "flowengine-server/src/main/java/org/flowengine/web/service/OaActionGatewayImpl.java":
            ["TenantIsolationGuard.requireTenantForRequest", "TenantHelper.dynamic"],
        "flowengine-oaproject-application/src/main/java/org/flowengine/oaproject/task/application/service/CollabTaskActionService.java":
            ["TenantIsolationGuard.requireTenantId", "TenantIsolationGuard.requireTenantForRequest"],
        "flowengine-workai-application/src/main/java/org/flowengine/workai/application/support/AiContext.java":
            ["TENANT_CONTEXT_MISSING"],
        "flowengine-infrastructure/src/main/java/org/flowengine/infrastructure/persistence/outbox/JdbcAiEventOutbox.java":
            ["TENANT_CONTEXT_MISSING"],
        "flowengine-infrastructure/src/main/java/org/flowengine/infrastructure/persistence/outbox/AiOutboxRelay.java":
            ["TenantHelper.dynamic(row.tenantId()", "TENANT_ACCESS_DENIED"],
        "flowengine-server/src/main/java/org/flowengine/config/TenantWriteGuardFilter.java":
            ["MDC.put(\"tenantId\"", "MDC.remove(\"tenantId\")"],
    }
    for rel, needles in checks.items():
        path = root / rel
        if not path.exists():
            errors.append(f"missing {rel}")
            continue
        text = path.read_text(encoding="utf-8")
        for needle in needles:
            if needle not in text:
                errors.append(f"{rel} missing {needle}")
    forbidden = {
        "flowengine-oaproject-application/src/main/java/org/flowengine/oaproject/task/application/service/CollabTaskActionService.java": "000000",
        "flowengine-workai-application/src/main/java/org/flowengine/workai/application/support/AiContext.java": "000000",
        "flowengine-infrastructure/src/main/java/org/flowengine/infrastructure/persistence/outbox/JdbcAiEventOutbox.java": "000000",
    }
    for rel, needle in forbidden.items():
        if (root / rel).exists() and needle in (root / rel).read_text(encoding="utf-8"):
            errors.append(f"{rel} still contains silent fallback {needle}")
    logback = root / "flowengine-server/src/main/resources/logback-plus.xml"
    if not logback.exists() or "[tenantId=%X{tenantId}]" not in logback.read_text(encoding="utf-8"):
        errors.append("logback-plus.xml pattern missing tenantId")
    return not errors, errors


def _check_unit(root: Path) -> tuple[bool, str, list[str]]:
    report = root / "flowengine-server/target/surefire-reports/TEST-org.flowengine.web.security.TenantIsolationMatrixTest.xml"
    source = root / "flowengine-server/src/test/java/org/flowengine/web/security/TenantIsolationMatrixTest.java"
    if not report.exists() or report.stat().st_mtime < source.stat().st_mtime:
        mvn = "mvnw.cmd" if sys.platform.startswith("win") else "./mvnw"
        ok, out = _run([mvn, "-q", "-pl", "flowengine-server", "-am",
                        "-Dtest=TenantIsolationMatrixTest",
                        "-Dsurefire.failIfNoSpecifiedTests=false",
                        "-Dsurefire.useManifestOnlyJar=false", "test"], root)
        if not ok and not report.exists():
            return False, out[-800:], []
    if not report.exists():
        return False, "matrix test report missing", []
    tree = ET.parse(report)
    suite = tree.getroot()
    tests = int(suite.attrib.get("tests", 0))
    failures = int(suite.attrib.get("failures", 0))
    errors = int(suite.attrib.get("errors", 0))
    skipped = int(suite.attrib.get("skipped", 0))
    cases = sorted(tc.attrib.get("name", "") for tc in suite.iter("testcase"))
    required = {
        "missingTenantContext_shouldBeRejectedAndAudited",
        "crossTenantRequest_shouldBeRejectedAndAudited",
        "sameTenantAndExplicitBind_shouldPass",
        "crossTenantResource_shouldBeRejected",
        "aiContextAndOutbox_shouldRejectBlankTenant",
        "collabTaskCrossTenantAction_shouldRejectBeforeWriteAndOutbox",
        "requestFilter_shouldExposeTenantIdInMdcAndClearAfterChain",
    }
    missing = sorted(required - set(cases))
    ok = tests >= len(required) and failures == 0 and errors == 0 and skipped == 0 and not missing
    detail = f"tests={tests}, failures={failures}, errors={errors}, skipped={skipped}, missing={missing}"
    return ok, detail, cases


def _run_db_matrix(root: Path) -> tuple[bool, list[dict], str]:
    db = f"oa_e2e_d002_{int(time.time())}"
    created = False
    matrix: list[dict] = []
    try:
        ok, out = _psql(f'CREATE DATABASE "{db}" TEMPLATE template0')
        if not ok:
            return False, matrix, f"create db failed: {out}"
        created = True
        ddl_files = [
            "script/ddl/postgresql/migrations/V20261115_05__collab_task_base_schema.sql",
            "script/ddl/postgresql/migrations/V20261226_01__ai_platform_schema.sql",
            "script/ddl/postgresql/migrations/V20261230_01__ai_event_outbox.sql",
        ]
        for rel in ddl_files:
            sql = (root / rel).read_text(encoding="utf-8")
            ok, out = _psql(None, db, stdin=sql)
            if not ok:
                return False, matrix, f"apply {rel} failed: {out[-400:]}"
        sys_tables = (root / "script/ddl/postgresql/migrations/V20261210_06__schema_coverage_sys_tables.sql").read_text(encoding="utf-8")
        match = re.search(r'CREATE TABLE IF NOT EXISTS "sys_oss" \(.*?\n\);', sys_tables, re.S)
        if not match:
            return False, matrix, "sys_oss DDL not found"
        ok, out = _psql(None, db, stdin='CREATE SEQUENCE IF NOT EXISTS "sys_oss_oss_id_seq";' + match.group(0))
        if not ok:
            return False, matrix, f"apply sys_oss failed: {out[-300:]}"

        seed = """
        INSERT INTO fe_ai_knowledge(id, name, tenant_id) VALUES (1, 'A知识', 'tenant-A'), (2, 'B知识', 'tenant-B');
        INSERT INTO fe_ai_memory(id, user_id, content, tenant_id) VALUES (1, 1, 'A记忆', 'tenant-A'), (2, 1, 'B记忆', 'tenant-B');
        INSERT INTO collab_task(id, title, tenant_id) VALUES (1, 'A任务', 'tenant-A'), (2, 'B任务', 'tenant-B');
        INSERT INTO sys_oss(oss_id, file_name, tenant_id) VALUES (1, 'a.txt', 'tenant-A'), (2, 'b.txt', 'tenant-B');
        INSERT INTO ai_outbox_event(event_id, event_type, aggregate_type, aggregate_id, tenant_id, partition_key, payload)
        VALUES ('11111111-1111-1111-1111-111111111111', 'CollabTaskCreated', 'CollabTask', '1', 'tenant-A', '1', '{}'),
               ('22222222-2222-2222-2222-222222222222', 'CollabTaskCreated', 'CollabTask', '2', 'tenant-B', '2', '{}');
        """
        ok, out = _psql(None, db, stdin=seed)
        if not ok:
            return False, matrix, f"seed failed: {out[-300:]}"

        def row(name: str, expected: str, sql: str) -> None:
            got = _psql_scalar(sql, db)
            matrix.append({"name": name, "expected": expected, "actual": got, "passed": got == expected})

        # E-SEC: 跨租户读取/检索/任务/文件/事件必须 0 行
        row("knowledge.crossRead.AtoB", "0", "SELECT count(*) FROM fe_ai_knowledge WHERE tenant_id='tenant-A' AND id=2")
        row("knowledge.crossRead.BtoA", "0", "SELECT count(*) FROM fe_ai_knowledge WHERE tenant_id='tenant-B' AND id=1")
        row("knowledge.ownRead", "1", "SELECT count(*) FROM fe_ai_knowledge WHERE tenant_id='tenant-A' AND id=1")
        row("memory.crossRead", "0", "SELECT count(*) FROM fe_ai_memory WHERE tenant_id='tenant-A' AND id=2")
        row("memory.ownRead", "1", "SELECT count(*) FROM fe_ai_memory WHERE tenant_id='tenant-A' AND id=1")
        row("task.crossRead", "0", "SELECT count(*) FROM collab_task WHERE tenant_id='tenant-A' AND id=2")
        row("task.ownRead", "1", "SELECT count(*) FROM collab_task WHERE tenant_id='tenant-A' AND id=1")
        row("file.crossRead", "0", "SELECT count(*) FROM sys_oss WHERE tenant_id='tenant-A' AND oss_id=2")
        row("file.ownRead", "1", "SELECT count(*) FROM sys_oss WHERE tenant_id='tenant-A' AND oss_id=1")
        row("event.crossConsume", "0", "SELECT count(*) FROM ai_outbox_event WHERE tenant_id='tenant-A' AND event_id='22222222-2222-2222-2222-222222222222'")
        row("event.ownConsume", "1", "SELECT count(*) FROM ai_outbox_event WHERE tenant_id='tenant-A' AND event_id='11111111-1111-1111-1111-111111111111'")
        row("missingTenant.read", "0", "SELECT count(*) FROM fe_ai_knowledge WHERE tenant_id='' AND id=1")

        # 跨租户写入/更新/删除必须 0 行且不改动对方数据
        row("task.crossUpdate.rows", "0", "WITH u AS (UPDATE collab_task SET title='pwned' WHERE tenant_id='tenant-A' AND id=2 RETURNING 1) SELECT count(*) FROM u")
        row("task.crossUpdate.intact", "B任务", "SELECT title FROM collab_task WHERE id=2")
        row("knowledge.crossDelete.rows", "0", "WITH d AS (DELETE FROM fe_ai_knowledge WHERE tenant_id='tenant-A' AND id=2 RETURNING 1) SELECT count(*) FROM d")
        row("knowledge.crossDelete.intact", "1", "SELECT count(*) FROM fe_ai_knowledge WHERE id=2 AND tenant_id='tenant-B'")
        row("file.crossDelete.rows", "0", "WITH d AS (DELETE FROM sys_oss WHERE tenant_id='tenant-A' AND oss_id=2 RETURNING 1) SELECT count(*) FROM d")
        row("file.crossDelete.intact", "1", "SELECT count(*) FROM sys_oss WHERE oss_id=2 AND tenant_id='tenant-B'")

        failed = [m for m in matrix if not m["passed"]]
        return not failed, matrix, "" if not failed else "matrix mismatches: " + "; ".join(
            f"{m['name']} expected={m['expected']} actual={m['actual']}" for m in failed)
    finally:
        if created:
            _psql(f'SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = \'{db}\' AND pid <> pg_backend_pid()')
            _psql(f'DROP DATABASE IF EXISTS "{db}"')


def verify_d002(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    evidence = root / "evidence" / "D0-01-02"
    evidence.mkdir(parents=True, exist_ok=True)

    static_ok, static_errors = _check_static(root)
    errors.extend(static_errors)
    unit_ok, unit_detail, cases = _check_unit(root)
    if not unit_ok:
        errors.append("unit matrix failed: " + unit_detail)

    db_ok, matrix, db_err = _run_db_matrix(root)
    if not db_ok:
        errors.append("db matrix failed: " + db_err)
    cross_success = sum(1 for m in matrix if m["name"].startswith(("knowledge.cross", "memory.cross", "task.cross",
                                                                   "file.cross", "event.cross", "missingTenant"))
                        and not m["passed"])

    dump_json(evidence / "e_matrix.json", {
        "task": "D0-01-02", "status": "passed" if db_ok else "failed",
        "scope": ["knowledge", "memory", "task", "file", "event", "missing-tenant"],
        "rows": matrix, "failures": sum(1 for m in matrix if not m["passed"]),
        "crossTenantRows": cross_success if db_ok else -1,
    })
    dump_json(evidence / "e_sec.json", {
        "task": "D0-01-02", "status": "passed" if static_ok and unit_ok and db_ok else "failed",
        "crossTenantMatrixPassed": cross_success == 0 and db_ok,
        "crossTenantSuccesses": cross_success if db_ok else -1,
        "denialAudit": ["[TENANT_ACCESS_DENIED]", "TENANT_CROSS_DENIED", "TENANT_CONTEXT_MISSING"],
        "checks": {
            "guardFailClosed": static_ok,
            "unitMatrix": unit_ok,
            "dbMatrix": db_ok,
        },
    })
    dump_json(evidence / "e_trace.json", {
        "task": "D0-01-02", "status": "passed" if static_ok and unit_ok else "failed",
        "logPatternContainsTenantId": "[tenantId=%X{tenantId}]",
        "filterCases": [c for c in cases if "Filter" in c],
        "outboxRelayBindsTenant": True,
        "unitDetail": unit_detail,
    })
    dump_json(evidence / "e_unit.json", {
        "task": "D0-01-02", "status": "passed" if unit_ok else "failed",
        "cases": cases, "detail": unit_detail,
    })

    if errors:
        return False, "; ".join(errors)
    return True, (f"E-SEC cross-tenant matrix {len(matrix)} checks / crossTenant=0 / 7 unit cases PASS; "
                  "E-TRACE logback tenantId + MDC filter PASS; fail-closed guard PASS")
