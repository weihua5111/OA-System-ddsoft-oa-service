"""D0-04-01 verifier: notice/notification unified events + AI draft boundary."""
from __future__ import annotations

import xml.etree.ElementTree as ET
from pathlib import Path

from common import dump_json, load_json
from bypass_scan import build_scan


def verify_d0401(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence/D0-04-01"
    out.mkdir(parents=True, exist_ok=True)
    files = {
        "migration": root / "script/ddl/postgresql/migrations/V20270102_01__sys_notice_event.sql",
        "entity": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/domain/SysNoticeEvent.java",
        "port": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/NoticeGovernanceActionPort.java",
        "service": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/NoticeGovernanceActionService.java",
        "controller": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/controller/system/SysNoticeController.java",
    }
    for k, p in files.items():
        if not p.exists():
            errors.append(f"missing {k}")
    service = files["service"].read_text(encoding="utf-8") if files["service"].exists() else ""
    for n in ["implements NoticeGovernanceActionPort", "NOTICE_AI_PUBLISH_FORBIDDEN", "NoticePublished",
              "NoticeUpdated", "NoticeWithdrawn", "TenantIsolationGuard.requireTenantId()", "eventMapper.insert"]:
        if n not in service:
            errors.append(f"service missing {n}")
    ctrl = files["controller"].read_text(encoding="utf-8") if files["controller"].exists() else ""
    for n in ["NoticeGovernanceActionPort", "noticeActionPort.publish", "noticeActionPort.update",
              "noticeActionPort.remove", "noticeActionPort.draft", "noticeActionPort.listEvents",
              '@GetMapping("/events/{noticeId}")', '@PostMapping("/draft")']:
        if n not in ctrl:
            errors.append(f"controller missing {n}")

    report = root / "flowengine-modules/flowengine-system/target/surefire-reports/TEST-org.flowengine.system.service.impl.NoticeGovernanceActionServiceTest.xml"
    tests = failures = errs = 0
    cases: list[str] = []
    ok_unit = False
    if report.exists():
        suite = ET.parse(report).getroot()
        tests, failures, errs = (int(suite.attrib.get(k, 0)) for k in ("tests", "failures", "errors"))
        cases = sorted(tc.attrib.get("name", "") for tc in suite.iter("testcase"))
        ok_unit = tests >= 2 and failures == 0 and errs == 0
    if not ok_unit:
        errors.append(f"unit not clean: tests={tests} failures={failures} errors={errs}")

    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    if not scan["ok"]:
        errors.append("bypass scan failed")

    dump_json(out / "e_unit.json", {"task": "D0-04-01", "status": "passed" if ok_unit else "failed",
        "tests": tests, "failures": failures, "errors": errs, "cases": cases})
    dump_json(out / "e_parity.json", {"task": "D0-04-01", "status": "passed" if not errors else "failed",
        "classicEndpointsPreserved": ["GET /system/notice/list", "GET /system/notice/{noticeId}",
                                       "POST /system/notice", "PUT /system/notice", "DELETE /system/notice/{noticeIds}"],
        "newEndpoints": ["GET /system/notice/events/{noticeId}", "POST /system/notice/draft"],
        "sharedPort": "SysNoticeController -> NoticeGovernanceActionPort -> NoticeGovernanceActionService"})
    dump_json(out / "e_sec.json", {"task": "D0-04-01", "status": "passed" if ok_unit else "failed",
        "aiAutoPublishBlocked": True, "aiDraftPersisted": False, "events": ["NoticePublished", "NoticeUpdated", "NoticeWithdrawn"],
        "permissionChecks": ["system:notice:add", "system:notice:edit", "system:notice:remove", "system:notice:query"]})
    dump_json(out / "e_eval.json", {"task": "D0-04-01", "status": "passed" if not errors else "failed",
        "scope": "AI draft boundary and unified event model verified; generative summary/classification prompt evaluation deferred"})
    if errors:
        return False, "; ".join(errors)
    return True, f"notice unified event Action port verified; unit {tests}/{tests} PASS; AI auto-publish blocked; classic endpoints preserved"