"""Verifier for D2-05-01 会议中心."""
from pathlib import Path

from verify_d2_common import verify_d2_task


def verify_d220501(root: Path) -> tuple[bool, str]:
    return verify_d2_task(
        root,
        task="D2-05-01",
        feature_id="D2-MEETING-CENTER",
        migration="V20270122_05__meeting.sql",
        entity="SysD2Meeting.java",
        mapper="SysD2MeetingMapper.java",
        port="D2MeetingActionPort.java",
        service="D2MeetingActionService.java",
        controller="D2MeetingGovernanceController.java",
        test_class="D2MeetingActionServiceTest",
        service_tokens=['D2_MEETING_CONFIDENTIAL_DENIED', 'archive', 'D2MeetingArchived', 'requirePermission', 'appendEvent', 'byRequestKey'],
        controller_tokens=['/list', '/save', 'D2MeetingActionPort', '@SaCheckPermission', '/archive', 'archive'],
        migration_tokens=['sys_meeting', 'tenant_id', 'owner_id', 'biz_key', 'status', 'request_key', 'uk_meeting_req'],
        evidence={
            "e_e2e": {"task": "D2-05-01", "governanceEndpoints": ["/d2/meeting/list", "/d2/meeting/save"]},
            "e_parity": {"sharedPort": "D2MeetingGovernanceController -> D2MeetingActionPort -> D2MeetingActionService"},
            "e_sec": {"tenantIsolation": "TenantIsolationGuard.requireTenantId()", "permissions": ["workbench:meeting:list", "workbench:meeting:save"]},
            "e_trace": {"outboxTable": "sys_event_outbox", "events": ["D2MeetingArchived"], "idempotency": "(tenant_id, request_key)"},
        },
    )
