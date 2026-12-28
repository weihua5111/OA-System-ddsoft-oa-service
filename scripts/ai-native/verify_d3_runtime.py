#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D3 P2 运行层验收：真实 PostgreSQL 迁移、真实 DB 集成测试、契约一致性、证据分级。

证据分级口径：只有真实 PostgreSQL 查询成功、真实 DB 集成测试 surefire 报告存在且
干净、MockMvc HTTP 报告存在且干净时，才允许给 E-A；否则如实降级并在产物里逐维度
写 executed=false + 未执行原因。支持 --dry-run 只计算/打印、不写任何文件。
"""
from __future__ import annotations

import argparse
import json
import os
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parents[2]
SYS = ROOT / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"
SUREFIRE = ROOT / "flowengine-modules/flowengine-system/target/surefire-reports"
OUT = ROOT / "evidence/D3-RUNTIME"

sys.path.insert(0, str(Path(__file__).resolve().parent))
from d3_slices_config import TASKS  # noqa: E402

D3_CODES = ["D3-01-01", "D3-01-02"] + [t["code"] for t in TASKS]
IT_REPORT = "TEST-org.flowengine.system.service.impl.D3RealDbIntegrationTest.xml"
MVC_REPORT = "TEST-org.flowengine.system.controller.D3ControllerMockMvcTest.xml"


def _db() -> object:
    import psycopg2
    # 凭据只从环境变量读取（PGPASSWORD / PGUSER / PGHOST / PGPORT / PGDATABASE），
    # 不在脚本里写死任何真实密码；缺失时交给 libpq（.pgpass 或连接失败并如实记录）。
    return psycopg2.connect(
        host=os.environ.get("PGHOST") or os.environ.get("D3_PG_HOST", "127.0.0.1"),
        port=int(os.environ.get("PGPORT") or os.environ.get("D3_PG_PORT", "5432")),
        user=os.environ.get("PGUSER") or os.environ.get("D3_PG_USER", "postgres"),
        password=os.environ.get("PGPASSWORD") or os.environ.get("D3_PG_PASSWORD"),
        dbname=os.environ.get("PGDATABASE") or os.environ.get("D3_PG_DATABASE", "postgres"),
    )


def _dump(path: Path, obj: object) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def _parse_suite(path: Path) -> dict[str, Any]:
    if not path.exists():
        return {
            "exists": False, "tests": 0, "failures": 0, "errors": 0, "skipped": 0, "cases": [],
            "executed": False, "reason": f"missing surefire report: {path.name}（未执行）",
        }
    root = ET.parse(path).getroot()
    tests = int(root.attrib.get("tests", 0))
    failures = int(root.attrib.get("failures", 0))
    errors = int(root.attrib.get("errors", 0))
    skipped = int(root.attrib.get("skipped", 0))
    cases = sorted(tc.attrib.get("name", "") for tc in root.iter("testcase"))
    executed = tests > 0 and skipped < tests
    reason = None
    if not executed:
        reason = f"surefire report tests={tests} skipped={skipped}，没有真实执行用例"
    return {
        "exists": True, "tests": tests, "failures": failures, "errors": errors, "skipped": skipped,
        "cases": cases, "executed": executed, "reason": reason,
    }


def resolve_grade(*, runtime_verified: bool, static_verified: bool) -> str:
    """只有真实运行产物全部通过才给 E-A；否则静态核对为 E-B，无静态核对为 E-C。"""
    if runtime_verified:
        return "E-A"
    return "E-B" if static_verified else "E-C"


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="D3 runtime verifier (read-only with --dry-run)")
    parser.add_argument("--dry-run", action="store_true",
                        help="只计算并打印判定结果，不写 evidence/D3-*/summary.json 或 D3-RUNTIME")
    args = parser.parse_args(argv)
    dry_run = args.dry_run
    errors: list[str] = []
    contract_errors: list[str] = []

    # 1) 真实 PostgreSQL 迁移核对（只读查询；失败时如实记录未执行）
    db_executed = False
    db_reason: str | None = None
    db_version: str | None = None
    mig_report: list[dict[str, Any]] = []
    d3_tables = 0
    confirm_cols = 0
    try:
        c = _db()
        try:
            cur = c.cursor()
            cur.execute("SELECT version()")
            row = cur.fetchone()
            db_version = str(row[0]) if row else None
            cur.execute(
                "SELECT version, success FROM flyway_schema_history "
                "WHERE version LIKE '20270131.%' ORDER BY installed_rank")
            flyway = {v: ok for v, ok in cur.fetchall()}
            migrations = sorted((ROOT / "script/ddl/postgresql/migrations").glob("V20270131_*.sql"))
            for m in migrations:
                num = int(re.search(r"V20270131_(\d+)__", m.name).group(1))
                if num > 15:
                    continue  # >15 为并行线迁移，不属于 D3 范围
                ver = f"20270131.{num:02d}"
                ok = flyway.get(ver) is True
                mig_report.append({"migration": m.name, "flywayVersion": ver, "applied": ok})
                if not ok:
                    errors.append(f"migration not applied in real PostgreSQL: {m.name}")
            cur.execute(
                "SELECT count(*) FROM information_schema.tables "
                "WHERE table_schema='public' AND table_name LIKE 'sys_d3%'")
            d3_tables = int(cur.fetchone()[0])
            cur.execute(
                "SELECT count(*) FROM information_schema.columns "
                "WHERE table_name='sys_d3_confirmation'")
            confirm_cols = int(cur.fetchone()[0])
            if d3_tables < 14:
                errors.append(f"D3 tables in real DB = {d3_tables} (<14)")
            db_executed = True
        finally:
            c.close()
    except Exception as exc:  # psycopg2 缺失、连接失败、查询失败均如实标注未执行
        db_reason = f"real PostgreSQL check not executed: {type(exc).__name__}: {exc}"
        errors.append(db_reason)

    migrations_ok = bool(mig_report) and all(m["applied"] for m in mig_report)

    # 2) 真实 DB 集成测试结果
    it = _parse_suite(SUREFIRE / IT_REPORT)
    it_executed = it["executed"]
    it_clean = (
        it_executed and it["tests"] >= 6 and it["failures"] == 0
        and it["errors"] == 0 and it["skipped"] == 0
    )
    if not it["exists"]:
        errors.append(f"missing real DB integration test surefire report: {IT_REPORT}")
    elif not it_executed:
        errors.append(f"real DB integration test not executed: tests={it['tests']} skipped={it['skipped']}")
    elif not it_clean:
        errors.append(
            f"real DB integration test not clean: tests={it['tests']} "
            f"failures={it['failures']} errors={it['errors']} skipped={it['skipped']}")

    # 3) 全量单测 + 集成测试汇总
    all_reports = sorted(SUREFIRE.glob("TEST-org.flowengine.system.service.impl.D3*.xml"))
    all_tests = all_fail = all_skipped = 0
    for report in all_reports:
        r = ET.parse(report).getroot()
        all_tests += int(r.attrib.get("tests", 0))
        all_fail += int(r.attrib.get("failures", 0)) + int(r.attrib.get("errors", 0))
        all_skipped += int(r.attrib.get("skipped", 0))
    all_executed = bool(all_reports) and all_tests > all_skipped
    all_clean = all_executed and all_fail == 0 and all_skipped == 0 and all_tests >= 81
    if not all_executed:
        errors.append("no executed D3 surefire tests found")
    elif not all_clean:
        errors.append(
            f"D3 total tests not clean: tests={all_tests} failures={all_fail} skipped={all_skipped}")

    # 3b) Controller MockMvc HTTP 冒烟
    mvc = _parse_suite(SUREFIRE / MVC_REPORT)
    mvc_executed = mvc["executed"]
    mvc_clean = (
        mvc_executed and mvc["tests"] >= 11 and mvc["failures"] == 0
        and mvc["errors"] == 0 and mvc["skipped"] == 0
    )
    if not mvc["exists"]:
        errors.append(f"missing D3 Controller MockMvc surefire report: {MVC_REPORT}")
    elif not mvc_executed:
        errors.append(f"D3 Controller MockMvc not executed: tests={mvc['tests']} skipped={mvc['skipped']}")
    elif not mvc_clean:
        errors.append(
            f"D3 Controller MockMvc not clean: tests={mvc['tests']} "
            f"failures={mvc['failures']} errors={mvc['errors']} skipped={mvc['skipped']}")

    # 4) 契约一致性：Controller 路由/权限/端点 vs spec（静态核对，非真跑）
    contract_report = []
    for t in TASKS:
        cls = t["entity"]
        route = t["route"]
        ctrl_path = SYS / "controller/system" / f"{cls}GovernanceController.java"
        ui_path = ROOT / "spec/ui" / f"{t['slug']}.json"
        ctrl = ctrl_path.read_text(encoding="utf-8") if ctrl_path.exists() else ""
        if not ctrl_path.exists():
            contract_errors.append(f"missing controller: {ctrl_path}")
        if not ui_path.exists():
            contract_errors.append(f"missing ui spec: {ui_path}")
            ui: dict[str, Any] = {}
        else:
            ui = json.loads(ui_path.read_text(encoding="utf-8"))
        fallback = ui.get("fallback") or {}
        ctrl_route_ok = bool(ctrl) and f'"{route}"' in ctrl
        frontend_route = t.get("frontend_route")
        frontend_component = t.get("frontend_component")
        if frontend_route is not None or frontend_component is not None:
            frontend_ok = (
                (frontend_route is None or fallback.get("classicRoute") == frontend_route)
                and (frontend_component is None or fallback.get("component") == frontend_component)
            )
            route_label = frontend_route or route
        else:
            frontend_ok = fallback.get("classicRoute") == route
            route_label = route
        route_ok = ctrl_route_ok and frontend_ok
        if not ctrl_route_ok:
            contract_errors.append(f"controller route missing: {t['code']} {route}")
        if not frontend_ok:
            contract_errors.append(f"ui fallback mismatch: {t['code']} {route_label}")
        perms = [t["perm_query"], t["perm_write"], t["perm_act"]]
        perms_ok = all(f'@SaCheckPermission("{perm}")' in ctrl for perm in perms)
        for perm in perms:
            if f'@SaCheckPermission("{perm}")' not in ctrl:
                contract_errors.append(f"permission missing in controller: {t['code']} {perm}")
        endpoints = ["/list", "/save", "/act", "/confirm"]
        endpoints_ok = all(f'"{endpoint}"' in ctrl for endpoint in endpoints)
        for endpoint in endpoints:
            if f'"{endpoint}"' not in ctrl:
                contract_errors.append(f"endpoint missing: {t['code']} {endpoint}")
        contract_report.append({
            "task": t["code"], "route": route,
            "frontendRoute": frontend_route or route,
            "frontendComponent": frontend_component,
            "routeMatch": route_ok, "permissionsPresent": perms_ok, "endpointsPresent": endpoints_ok,
            "uiParity": route_ok and perms_ok and endpoints_ok,
            "permissions": perms, "endpoints": endpoints,
        })
    errors.extend(contract_errors)

    # 5) 证据分级：只有真实运行产物全部通过才允许 E-A
    runtime_verified = (
        db_executed and migrations_ok and d3_tables >= 14 and confirm_cols > 0
        and it_executed and it_clean and mvc_executed and mvc_clean
        and all_executed and all_clean
    )
    static_verified = bool(contract_report) and not contract_errors
    grade = resolve_grade(runtime_verified=runtime_verified, static_verified=static_verified)
    confidence = "high" if grade == "E-A" else "medium"
    if grade == "E-A":
        grade_reason = "真实 PostgreSQL 迁移查询 + 真实 DB 集成测试 + MockMvc HTTP 报告全部存在且干净"
    else:
        missing_runtime = [
            r for r in (
                db_reason,
                None if it_executed and it_clean else (
                    it.get("reason") or
                    f"D3RealDbIntegrationTest tests={it['tests']} failures={it['failures']} "
                    f"errors={it['errors']} skipped={it['skipped']}"),
                None if mvc_executed and mvc_clean else (
                    mvc.get("reason") or
                    f"D3ControllerMockMvcTest tests={mvc['tests']} failures={mvc['failures']} "
                    f"errors={mvc['errors']} skipped={mvc['skipped']}"),
                None if all_executed and all_clean else (
                    f"allD3Tests tests={all_tests} failures={all_fail} skipped={all_skipped}"),
            ) if r
        ]
        grade_reason = "未同时满足真实 DB/HTTP 运行产物条件：" + "; ".join(missing_runtime)

    real_postgres = {
        "executed": db_executed,
        "reason": None if db_executed else db_reason,
        "version": db_version,
        "d3Tables": d3_tables if db_executed else None,
        "confirmationColumns": confirm_cols if db_executed else None,
        "migrations": mig_report if db_executed else [],
        "allMigrationsApplied": migrations_ok if db_executed else False,
    }
    real_db_it = {
        "executed": it_executed,
        "reason": None if (it_executed and it_clean) else (
            it.get("reason") or
            f"tests={it['tests']} failures={it['failures']} errors={it['errors']} skipped={it['skipped']}"),
        "tests": it["tests"], "failures": it["failures"], "errors": it["errors"], "skipped": it["skipped"],
        "cases": it["cases"],
        "method": "真实 JDBC + MyBatis-Plus 直连 PostgreSQL 执行" if it_executed else "未执行",
    }
    http_mvc = {
        "executed": mvc_executed,
        "reason": None if (mvc_executed and mvc_clean) else (
            mvc.get("reason") or
            f"tests={mvc['tests']} failures={mvc['failures']} errors={mvc['errors']} skipped={mvc['skipped']}"),
        "tests": mvc["tests"], "failures": mvc["failures"], "errors": mvc["errors"], "skipped": mvc["skipped"],
        "method": "D3ControllerMockMvcTest 真实 MockMvc 路由/JSON 契约/参数校验/权限注解" if mvc_executed else "未执行",
    }
    runtime_verification = {
        "grade": grade,
        "runtimeVerified": runtime_verified,
        "gradeReason": grade_reason,
        "realPostgres": real_postgres,
        "realDbIntegration": real_db_it,
        "httpMockMvc": http_mvc,
        "evidence": "evidence/D3-RUNTIME/summary.json",
    }
    method_text = (
        "javac 定点编译 + JUnit surefire 真实单测 + 真实 PostgreSQL 迁移/集成测试 + MockMvc HTTP 冒烟 + 静态契约/源码核对"
        if grade == "E-A" else
        "javac 定点编译 + JUnit surefire 单测 + 静态契约/源码核对；真实 PostgreSQL/MockMvc 运行产物不完整，"
        "逐维度 executed 标记见 runtimeVerification"
    )

    # 5a) 各 D3 任务 summary.json（dry-run 时只记录计划，不落盘）
    # 注意：运行层（D3-RUNTIME）证据与各卡自身的六个维度是两件事。
    # 这里**不再**把 D3-RUNTIME 的等级写进各卡 summary——各卡六维度（e_contract/e_e2e/...）
    # 仍是 not-executed，等级由 evidence_grade.py / _regrade_d3.py 持有；这里只加运行层指针。
    planned_summaries = []
    for code in D3_CODES:
        sp = ROOT / "evidence" / code / "summary.json"
        if not sp.exists():
            errors.append(f"missing evidence summary: {code}")
            continue
        runtime_layer = {
            "evidence": "evidence/D3-RUNTIME/summary.json",
            "grade": grade,
            "runtimeVerified": runtime_verified,
            "note": ("运行层证据（真实 PostgreSQL 迁移核对 / 真实 DB 集成测试 / MockMvc HTTP 冒烟）"
                     "独立于本卡六个维度；本卡等级由 evidence_grade.py 与 _regrade_d3.py 持有，不由此脚本覆盖"),
        }
        if dry_run:
            planned_summaries.append({"code": code, "runtimeLayer": runtime_layer})
            continue
        s = json.loads(sp.read_text(encoding="utf-8"))
        s["runtimeLayer"] = runtime_layer
        sp.write_text(json.dumps(s, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    status = "passed" if not errors else "failed"
    summary_obj = {
        "task": "D3-RUNTIME", "status": status,
        "evidenceGrade": grade, "evidenceConfidence": confidence,
        "gradeReason": grade_reason,
        "realPostgres": real_postgres,
        "realDbIntegrationTest": real_db_it,
        "allD3Tests": {
            "executed": all_executed,
            "reason": None if all_executed else "未找到已执行的 D3 surefire 报告",
            "tests": all_tests, "failures": all_fail, "skipped": all_skipped,
            "mockMvcTests": mvc["tests"], "mockMvcFailures": mvc["failures"] + mvc["errors"],
            "grandTotal": all_tests + mvc["tests"],
        },
        "httpMockMvc": http_mvc,
        "contractConsistency": {
            "executed": False,
            "reason": "静态源码/契约核对，未执行真实 HTTP/DB 契约测试",
            "consistent": static_verified,
            "tasks": contract_report,
        },
        "errors": errors,
        "method": method_text,
    }
    if dry_run:
        print(json.dumps({
            "dryRun": True,
            "summary": summary_obj,
            "plannedSummaries": planned_summaries,
        }, ensure_ascii=False, indent=2))
        return 0 if not errors else 1

    _dump(OUT / "summary.json", summary_obj)
    if errors:
        print("[verify:D3-RUNTIME] FAILED")
        for e in errors:
            print("  -", e)
        return 1
    print(f"[verify:D3-RUNTIME] PASSED: {len(mig_report)} migrations, "
          f"{it['tests']} real-DB tests, {mvc['tests']} MockMvc HTTP tests, "
          f"{all_tests + mvc['tests']} total D3 tests, {len(contract_report)} contracts consistent; "
          f"evidenceGrade={grade}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
