"""Verifier for D2-04-01 日程与冲突检测."""
from pathlib import Path

from verify_d2_common import verify_d2_task


def verify_d220401(root: Path) -> tuple[bool, str]:
    return verify_d2_task(
        root,
        task="D2-04-01",
        feature_id="D2-SCHEDULE",
        migration="V20270122_04__schedule.sql",
        entity="SysD2Schedule.java",
        mapper="SysD2ScheduleMapper.java",
        port="D2ScheduleActionPort.java",
        service="D2ScheduleActionService.java",
        controller="D2ScheduleGovernanceController.java",
        test_class="D2ScheduleActionServiceTest",
        service_tokens=['D2_SCHEDULE_CONFLICT', 'createSchedule', 'D2ScheduleCreated', 'requirePermission', 'appendEvent', 'byRequestKey'],
        controller_tokens=['/list', '/save', 'D2ScheduleActionPort', '@SaCheckPermission', '/create', 'createSchedule'],
        migration_tokens=['sys_schedule', 'tenant_id', 'owner_id', 'biz_key', 'status', 'request_key', 'uk_schedule_req'],
        evidence={
            "e_e2e": {"task": "D2-04-01", "governanceEndpoints": ["/d2/schedule/list", "/d2/schedule/save"]},
            "e_parity": {"sharedPort": "D2ScheduleGovernanceController -> D2ScheduleActionPort -> D2ScheduleActionService"},
            "e_sec": {"tenantIsolation": "TenantIsolationGuard.requireTenantId()", "permissions": ["workbench:schedule:list", "workbench:schedule:save"]},
            "e_trace": {"outboxTable": "sys_event_outbox", "events": ["D2ScheduleCreated"], "idempotency": "(tenant_id, request_key)"},
        },
    )
