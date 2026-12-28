#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
STUDIO-AI-03-WP2：现有 studio_page 全量只读回放（Python 读库 + Java 同源校验器）。
- 仅使用只读连接（readonly=True）执行 SELECT，密码只从 %APPDATA%/postgresql/pgpass.conf 读取、绝不打印/落盘；
- 回放前后各取一次 studio_page 快照（id/revision/del_flag/md5(content)/length/update_time）并比对，证明未改库；
- 逐页交给 Java StudioUiDocumentReplayCli（同源 Schema 校验 + v1 兼容往返），输出证据 JSON 与日志；
- 脚本不修改数据库，不修改 Schema。

用法（在 ddsoft-oa-service 仓库根，先完成 Java 编译与 runtime classpath 生成）：
  mvn -o -q -pl flowengine-studio-domain,flowengine-studio-application -DskipTests compile
  mvn -o -q -pl flowengine-studio-application dependency:build-classpath -Dmdep.outputFile=target\\wp2-cp.txt -DincludeScope=runtime
  py scripts/ai-native/replay_studio_pages_v2.py
20261227-chenweihua
"""
from __future__ import annotations

import hashlib
import json
import os
import re
import subprocess
import sys
from collections import Counter
from pathlib import Path

import psycopg2

SCRIPT_PATH = Path(__file__).resolve()
SERVICE_ROOT = SCRIPT_PATH.parents[2]
WEB_ROOT = SERVICE_ROOT.parent / "ddsoft-oa-web"
EVIDENCE_DIR = WEB_ROOT / "docs" / "ai-native" / "evidence" / "STUDIO-AI-03"
EVIDENCE_JSON = EVIDENCE_DIR / "wp2_page_replay.json"
EVIDENCE_LOG = EVIDENCE_DIR / "wp2_page_replay.log"
APP_TARGET = SERVICE_ROOT / "flowengine-studio-application" / "target"
INPUT_JSON = APP_TARGET / "wp2-replay-input.json"
CLASSPATH_FILE = APP_TARGET / "wp2-cp.txt"
CLASSES_DIR = APP_TARGET / "classes"
JAVA_MAIN = "org.flowengine.studio.application.document.StudioUiDocumentReplayCli"
CATALOG_POLICY = "tolerant"

DB_HOST = "127.0.0.1"
DB_PORT = 5432
DB_NAME = "postgres"
DB_USER = "postgres"


def read_pg_password() -> str:
    appdata = os.environ.get("APPDATA", "")
    pgpass = Path(appdata) / "postgresql" / "pgpass.conf"
    if not pgpass.is_file():
        raise RuntimeError(f"未找到 pgpass.conf: {pgpass}")
    for line in pgpass.read_text(encoding="utf-8", errors="replace").splitlines():
        stripped = line.strip()
        if not stripped or stripped.startswith("#"):
            continue
        parts = stripped.split(":", 4)
        if len(parts) == 5 and parts[4]:
            return parts[4]
    raise RuntimeError("pgpass.conf 中没有有效的 host:port:db:user:password 行")


def snapshot(conn) -> list[list]:
    with conn.cursor() as cur:
        cur.execute(
            "SELECT id::text, revision, del_flag, md5(content), length(content), update_time::text "
            "FROM studio_page ORDER BY id"
        )
        rows = []
        for row in cur.fetchall():
            rows.append([
                row[0],
                None if row[1] is None else int(row[1]),
                None if row[2] is None else str(row[2]),
                row[3],
                None if row[4] is None else int(row[4]),
                row[5],
            ])
        return rows


def load_pages(conn) -> list[dict]:
    with conn.cursor() as cur:
        cur.execute("SELECT id::text, del_flag, revision, content FROM studio_page ORDER BY id")
        pages = []
        for row in cur.fetchall():
            content = row[3]
            if isinstance(content, (bytes, bytearray)):
                content = bytes(content).decode("utf-8", errors="replace")
            pages.append({
                "pageId": row[0],
                "delFlag": None if row[1] is None else str(row[1]),
                "revision": 0 if row[2] is None else int(row[2]),
                "content": content,
            })
        return pages


def digest(rows: list[list]) -> str:
    raw = json.dumps(rows, ensure_ascii=False, sort_keys=True, separators=(",", ":"))
    return hashlib.sha256(raw.encode("utf-8")).hexdigest()


def normalize_path(path: str) -> str:
    return re.sub(r"\[\d+\]", "[*]", path or "$")


def issue_signature(issue: dict) -> str:
    code = issue.get("code", "")
    keyword = issue.get("keyword") or ""
    if code == "SCHEMA_VIOLATION" and keyword:
        return f"{code}:{keyword}:{normalize_path(issue.get('path', ''))}"
    return f"{code}:{normalize_path(issue.get('path', ''))}"


def failure_classification(page: dict, issue: dict) -> str:
    code = issue.get("code", "")
    path = normalize_path(issue.get("path", ""))
    keyword = issue.get("keyword") or ""
    if code == "SCHEMA_VIOLATION":
        return f"SCHEMA_VIOLATION:{keyword}:{path}"
    return f"{code}:{path}"


def schema_adjustment_suggestion(signature: str, pages: list[str], issue_count: int,
                                 del_flag_counts: dict, sample_message: str) -> dict:
    active = del_flag_counts.get("active", 0)
    deleted = del_flag_counts.get("deleted", 0)
    if signature == "SCHEMA_VIOLATION:required:$.nodes[*].groupId":
        suggestion = (
            "真实存量节点缺失 required 字段 groupId（活跃页 %d 个 / 删除页 %d 个，共 %d 个节点命中）。"
            "建议二选一由契约所有者确认：① 迁移时统一补 groupId:null（数据规范化优先）；"
            "② 若认定 groupId 语义上可选，则将其从 node.required 移除并保留 properties 中 nullable 定义。本 WP 未修改 Schema。"
            % (active, deleted, issue_count)
        )
        category = "schema_required_field_missing"
    elif signature.startswith("UNSUPPORTED_VERSION:"):
        suggestion = (
            "页面根带 version 字段且值非 \"2.0\"（共 %d 页，活跃 %d / 删除 %d）。"
            "Schema 锁定 version=const \"2.0\" 属有意约束，不建议放宽；建议在迁移/回放前由数据修复脚本剥离非法 version "
            "或将该页归为脏数据不纳入升级。" % (len(set(pages)), active, deleted)
        )
        category = "unsupported_legacy_version"
    elif signature == "SCHEMA_VIOLATION:anyOf:$.background":
        category = "schema_constraint_mismatch"
        suggestion = (
            "存量页 background 使用历史 CSS 颜色字符串（如 \"#f9fafb\"），Schema CanvasBackground 仅接受对象或 null"
            "（活跃 %d / 删除 %d，共 %d 条问题）。建议二选一：① 迁移为 {\"type\":\"solid\",\"color\":\"#f9fafb\"}；"
            "② 在 root background 的 anyOf 增加 {\"type\":\"string\"} 兼容历史数据。需契约所有者确认，本 WP 未修改 Schema。"
            % (active, deleted, issue_count)
        )
    elif signature == "SCHEMA_VIOLATION:type:$.guides":
        category = "schema_constraint_mismatch"
        suggestion = (
            "存量页 guides 为对象 {} 而非 array（活跃 %d / 删除 %d，共 %d 条问题）。"
            "建议 v1 升级/迁移脚本将非数组 guides 归一为 [] 或丢弃，不建议把 Schema guides 放宽为 object；本 WP 未修改 Schema。"
            % (active, deleted, issue_count)
        )
    elif signature == "SCHEMA_VIOLATION:type:$.activeBreakpointId":
        category = "schema_constraint_mismatch"
        suggestion = (
            "存量页显式 activeBreakpointId:null 而 Schema 仅允许 string（活跃 %d / 删除 %d，共 %d 条问题；"
            "TS 类型为可选 string）。建议 Schema 放宽为 type:[\"string\",\"null\"]，或 v1 升级/迁移时移除 null 键；本 WP 未修改 Schema。"
            % (active, deleted, issue_count)
        )
    elif signature == "SCHEMA_VIOLATION:required:$.preview.contentMode":
        category = "schema_required_field_missing"
        suggestion = (
            "存量页 preview 仅有 {\"layout\":\"center\"}，缺 required 字段 contentMode（活跃 %d / 删除 %d，共 %d 条问题）。"
            "建议 v1 升级/迁移补默认 contentMode='page'，或由契约所有者决定放宽 previewSettings.required；本 WP 未修改 Schema。"
            % (active, deleted, issue_count)
        )
    elif signature == "SCHEMA_VIOLATION:enum:$.preview.layout":
        category = "schema_constraint_mismatch"
        suggestion = (
            "存量页 preview.layout='center' 不在枚举 [fullscreen,centered,fixedSize,fixedWidth,fixedHeight]"
            "（活跃 %d / 删除 %d，共 %d 条问题）。建议迁移 center→centered，或在 Schema enum 增加旧值 center 兼容；本 WP 未修改 Schema。"
            % (active, deleted, issue_count)
        )
    elif signature.startswith("SCHEMA_VIOLATION:required:"):
        suggestion = (
            "存量页面存在缺失必填字段（活跃 %d / 删除 %d，共 %d 条问题，签名 %s）。"
            "请确认该字段是否应由 v1 升级补齐默认值，或从 Schema required 放宽；本 WP 未修改 Schema。"
            % (active, deleted, issue_count, signature)
        )
        category = "schema_required_field_missing"
    elif signature.startswith("SCHEMA_VIOLATION:"):
        suggestion = (
            "存量页面触发 Schema 约束（活跃 %d / 删除 %d，共 %d 条问题，签名 %s）。"
            "请核对是否为历史数据形态滞后；是否调整 Schema 需契约所有者确认，本 WP 未修改 Schema。"
            % (active, deleted, issue_count, signature)
        )
        category = "schema_constraint_mismatch"
    else:
        suggestion = (
            "非 Schema 规则失败（活跃 %d / 删除 %d，共 %d 条问题，签名 %s），属实现/数据约束，不建议放宽 Schema。"
            % (active, deleted, issue_count, signature)
        )
        category = "rule_violation"
    return {
        "signature": signature,
        "category": category,
        "pageCount": len(set(pages)),
        "issueCount": issue_count,
        "activePageCount": active,
        "deletedPageCount": deleted,
        "samplePageIds": sorted(set(pages))[:10],
        "sampleMessage": sample_message,
        "suggestion": suggestion,
        "schemaChanged": False,
    }


def main() -> int:
    EVIDENCE_DIR.mkdir(parents=True, exist_ok=True)
    lines: list[str] = []

    def emit(line: str) -> None:
        print(line)
        lines.append(line)

    if not CLASSES_DIR.is_dir() or not CLASSPATH_FILE.is_file():
        emit(f"[wp2-replay] ERROR 缺少 Java 编译产物或 runtime classpath: classes={CLASSES_DIR} cp={CLASSPATH_FILE}")
        return 2

    password = read_pg_password()
    conn = psycopg2.connect(
        host=DB_HOST, port=DB_PORT, dbname=DB_NAME, user=DB_USER, password=password
    )
    try:
        conn.set_session(readonly=True, autocommit=True)
        before = snapshot(conn)
        pages = load_pages(conn)
        after_load = snapshot(conn)
    finally:
        conn.close()

    if before != after_load:
        emit("[wp2-replay] ERROR 读取 pages 前后快照已不一致，终止")
        return 3

    emit(f"[wp2-replay] db={DB_HOST}:{DB_PORT}/{DB_NAME} rows={len(pages)} snapshotDigest={digest(before)}")
    emit(f"[wp2-replay] readonly=True mode=full(含 del_flag='1') catalogPolicy={CATALOG_POLICY}")

    INPUT_JSON.parent.mkdir(parents=True, exist_ok=True)
    INPUT_JSON.write_text(
        json.dumps({"pages": pages}, ensure_ascii=False), encoding="utf-8"
    )

    classpath = os.pathsep.join([str(CLASSES_DIR), CLASSPATH_FILE.read_text(encoding="utf-8").strip()])
    cmd = [
        "java", "-Dfile.encoding=UTF-8", "-cp", classpath, JAVA_MAIN,
        str(INPUT_JSON), str(EVIDENCE_JSON), CATALOG_POLICY,
    ]
    proc = subprocess.run(
        cmd, cwd=str(SERVICE_ROOT), capture_output=True, text=True,
        encoding="utf-8", errors="replace",
    )
    if proc.stdout.strip():
        emit(f"[wp2-replay] java-stdout: {proc.stdout.strip()}")
    if proc.returncode != 0:
        emit(f"[wp2-replay] ERROR java exit={proc.returncode}")
        if proc.stderr.strip():
            emit(f"[wp2-replay] java-stderr: {proc.stderr.strip()[:4000]}")
        EVIDENCE_LOG.write_text("\n".join(lines) + "\n", encoding="utf-8")
        return 4
    if not EVIDENCE_JSON.is_file():
        emit("[wp2-replay] ERROR Java 未生成回放输出 JSON")
        return 4

    conn = psycopg2.connect(
        host=DB_HOST, port=DB_PORT, dbname=DB_NAME, user=DB_USER, password=password
    )
    try:
        conn.set_session(readonly=True, autocommit=True)
        after = snapshot(conn)
    finally:
        conn.close()

    before_digest = digest(before)
    after_digest = digest(after)
    read_only_verified = before == after
    emit(f"[wp2-replay] snapshot after rows={len(after)} digest={after_digest} readOnlyVerified={read_only_verified}")

    replay = json.loads(EVIDENCE_JSON.read_text(encoding="utf-8"))
    page_results = replay.get("pages", [])

    ok_pages = [p for p in page_results if p.get("ok") is True]
    failed_pages = [p for p in page_results if p.get("ok") is not True]
    active_pages = [p for p in page_results if p.get("delFlag") != "1"]
    deleted_pages = [p for p in page_results if p.get("delFlag") == "1"]
    source_kinds = Counter(p.get("sourceKind") for p in page_results)

    groups = {}
    for page in failed_pages:
        page_id = page.get("pageId")
        del_flag = page.get("delFlag")
        for issue in page.get("issues", []) or []:
            if issue.get("severity") != "error":
                continue
            signature = failure_classification(page, issue)
            entry = groups.setdefault(signature, {
                "signature": signature,
                "pageIds": set(),
                "issueCount": 0,
                "activePageCount": 0,
                "deletedPageCount": 0,
                "sampleMessage": "",
                "codes": Counter(),
                "keywords": Counter(),
            })
            if page_id not in entry["pageIds"]:
                entry["pageIds"].add(page_id)
                if del_flag == "1":
                    entry["deletedPageCount"] += 1
                else:
                    entry["activePageCount"] += 1
            entry["issueCount"] += 1
            entry["codes"][issue.get("code")] += 1
            entry["keywords"][issue.get("keyword") or ""] += 1
            if not entry["sampleMessage"]:
                entry["sampleMessage"] = issue.get("message", "")

    failure_breakdown = []
    adjustment_candidates = []
    for signature, entry in sorted(groups.items(), key=lambda kv: (-len(kv[1]["pageIds"]), kv[0])):
        page_ids = sorted(entry["pageIds"], key=str)
        item = {
            "signature": signature,
            "pageCount": len(page_ids),
            "issueCount": entry["issueCount"],
            "activePageCount": entry["activePageCount"],
            "deletedPageCount": entry["deletedPageCount"],
            "samplePageIds": page_ids[:10],
            "sampleMessage": entry["sampleMessage"],
            "delFlagBreakdown": {
                "active": entry["activePageCount"],
                "deleted": entry["deletedPageCount"],
            },
        }
        failure_breakdown.append(item)
        adjustment_candidates.append(schema_adjustment_suggestion(
            signature, page_ids, entry["issueCount"],
            {"active": entry["activePageCount"], "deleted": entry["deletedPageCount"]},
            entry["sampleMessage"],
        ))

    warning_groups = {}
    for page in page_results:
        page_id = page.get("pageId")
        del_flag = page.get("delFlag")
        for issue in page.get("issues", []) or []:
            if issue.get("severity") != "warning":
                continue
            signature = failure_classification(page, issue)
            entry = warning_groups.setdefault(signature, {
                "signature": signature,
                "pageIds": set(),
                "issueCount": 0,
                "activePageCount": 0,
                "deletedPageCount": 0,
                "sampleMessage": "",
            })
            if page_id not in entry["pageIds"]:
                entry["pageIds"].add(page_id)
                if del_flag == "1":
                    entry["deletedPageCount"] += 1
                else:
                    entry["activePageCount"] += 1
            entry["issueCount"] += 1
            if not entry["sampleMessage"]:
                entry["sampleMessage"] = issue.get("message", "")

    warning_breakdown = []
    for signature, entry in sorted(warning_groups.items(), key=lambda kv: (-len(kv[1]["pageIds"]), kv[0])):
        warning_breakdown.append({
            "signature": signature,
            "pageCount": len(entry["pageIds"]),
            "issueCount": entry["issueCount"],
            "activePageCount": entry["activePageCount"],
            "deletedPageCount": entry["deletedPageCount"],
            "samplePageIds": sorted(entry["pageIds"], key=str)[:10],
            "sampleMessage": entry["sampleMessage"],
        })

    roundtrip_summary = {
        "okPageCount": len(ok_pages),
        "v2ToV1ToV2EqualTrue": sum(1 for p in ok_pages if (p.get("roundTrip") or {}).get("v2ToV1ToV2Equal") is True),
        "v2ToStringReReadEqualTrue": sum(1 for p in ok_pages if (p.get("roundTrip") or {}).get("v2SerializeReReadEqual") is True),
        "decompileMatchesOriginalTrue": sum(1 for p in ok_pages if (p.get("roundTrip") or {}).get("decompileMatchesOriginal") is True),
        "v2ToV1ToV2FailedPageIds": [
            p.get("pageId") for p in ok_pages if (p.get("roundTrip") or {}).get("v2ToV1ToV2Equal") is not True
        ],
        "v2SerializeReReadFailedPageIds": [
            p.get("pageId") for p in ok_pages if (p.get("roundTrip") or {}).get("v2SerializeReReadEqual") is not True
        ],
        "legacyKeysDroppedPageIds": [
            p.get("pageId") for p in ok_pages if (p.get("roundTrip") or {}).get("decompileMatchesOriginal") is not True
        ],
    }

    source_kind_counts = {k: v for k, v in sorted(source_kinds.items(), key=lambda kv: str(kv[0]))}
    summary = {
        "snapshotReadOnlyVerified": read_only_verified,
        "beforeRowCount": len(before),
        "afterRowCount": len(after),
        "snapshotDigestBefore": before_digest,
        "snapshotDigestAfter": after_digest,
        "totalPageCount": len(page_results),
        "activePageCount": len(active_pages),
        "deletedPageCount": len(deleted_pages),
        "okCount": len(ok_pages),
        "failedCount": len(failed_pages),
        "okActiveCount": sum(1 for p in ok_pages if p.get("delFlag") != "1"),
        "okDeletedCount": sum(1 for p in ok_pages if p.get("delFlag") == "1"),
        "failedActiveCount": sum(1 for p in failed_pages if p.get("delFlag") != "1"),
        "failedDeletedCount": sum(1 for p in failed_pages if p.get("delFlag") == "1"),
        "sourceKindCounts": source_kind_counts,
        "failureBreakdown": failure_breakdown,
        "warningPageCount": len({p.get("pageId") for p in page_results
                                 if any(i.get("severity") == "warning" for i in (p.get("issues") or []))}),
        "warningBreakdown": warning_breakdown,
        "schemaAdjustmentCandidates": adjustment_candidates,
        "roundTrip": roundtrip_summary,
        "readOnlyGuarantee": "psycopg2 conn.set_session(readonly=True, autocommit=True)；仅执行 SELECT；回放前后快照完全一致",
        "schemaModified": False,
        "catalogPolicy": CATALOG_POLICY,
    }
    replay["summary"] = summary
    EVIDENCE_JSON.write_text(
        json.dumps(replay, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )

    emit(f"[wp2-replay] schema={replay.get('schemaPath')} title={replay.get('schemaTitle')} catalog={replay.get('catalogPath')}")
    emit(f"[wp2-replay] totals pages={len(page_results)} active={len(active_pages)} deleted={len(deleted_pages)} "
         f"ok={len(ok_pages)} (active={summary['okActiveCount']}, deleted={summary['okDeletedCount']}) "
         f"failed={len(failed_pages)} (active={summary['failedActiveCount']}, deleted={summary['failedDeletedCount']})")
    emit(f"[wp2-replay] sourceKinds={json.dumps(source_kind_counts, ensure_ascii=False, sort_keys=True)}")
    emit(f"[wp2-replay] failureBreakdown groups={len(failure_breakdown)}")
    for item in failure_breakdown:
        emit(f"[wp2-replay]   - {item['signature']} pages={item['pageCount']} issues={item['issueCount']} "
             f"active={item['activePageCount']} deleted={item['deletedPageCount']} "
             f"samples={item['samplePageIds'][:5]}")
    emit(f"[wp2-replay] warningPages={summary['warningPageCount']} warningGroups={len(warning_breakdown)}")
    for item in warning_breakdown:
        emit(f"[wp2-replay]   ~ {item['signature']} pages={item['pageCount']} issues={item['issueCount']} "
             f"samples={item['samplePageIds'][:5]}")
    emit(f"[wp2-replay] roundTrip okPages={roundtrip_summary['okPageCount']} "
         f"v2ToV1ToV2Equal={roundtrip_summary['v2ToV1ToV2EqualTrue']} "
         f"v2SerializeReReadEqual={roundtrip_summary['v2ToStringReReadEqualTrue']} "
         f"decompileMatchesOriginal={roundtrip_summary['decompileMatchesOriginalTrue']}")
    emit(f"[wp2-replay] schemaAdjustmentCandidates count={len(adjustment_candidates)}")
    for item in adjustment_candidates:
        emit(f"[wp2-replay]   - [{item['category']}] {item['signature']}: {item['suggestion']}")
    emit(f"[wp2-replay] json={EVIDENCE_JSON}")
    emit(f"[wp2-replay] log={EVIDENCE_LOG}")

    EVIDENCE_LOG.write_text("\n".join(lines) + "\n", encoding="utf-8")

    if not read_only_verified:
        emit("[wp2-replay] ERROR 回放前后数据库快照不一致")
        return 5
    if roundtrip_summary["v2ToV1ToV2FailedPageIds"] or roundtrip_summary["v2SerializeReReadFailedPageIds"]:
        emit("[wp2-replay] ERROR 存在 ok 页面往返不一致，需修复映射器")
        return 6
    return 0


if __name__ == "__main__":
    sys.exit(main())
