"""Verifier for D2-03-01 个人空间与我的事项."""
from pathlib import Path

from verify_d2_common import verify_d2_task


def verify_d220301(root: Path) -> tuple[bool, str]:
    return verify_d2_task(
        root,
        task="D2-03-01",
        feature_id="D2-PERSONAL-SPACE",
        migration="V20270122_03__personal_space.sql",
        entity="SysD2PersonalItem.java",
        mapper="SysD2PersonalItemMapper.java",
        port="D2PersonalSpaceActionPort.java",
        service="D2PersonalSpaceActionService.java",
        controller="D2PersonalSpaceGovernanceController.java",
        test_class="D2PersonalSpaceActionServiceTest",
        service_tokens=['D2PersonalSummaryGenerated', 'summary', 'getOwnerId', 'requirePermission', 'appendEvent', 'byRequestKey'],
        controller_tokens=['/list', '/save', 'D2PersonalSpaceActionPort', '@SaCheckPermission', '/summary', 'summary'],
        migration_tokens=['sys_personal_space', 'tenant_id', 'owner_id', 'biz_key', 'status', 'request_key', 'uk_personal_space_req'],
        evidence={
            "e_e2e": {"task": "D2-03-01", "governanceEndpoints": ["/d2/personal-space/list", "/d2/personal-space/save"]},
            "e_parity": {"sharedPort": "D2PersonalSpaceGovernanceController -> D2PersonalSpaceActionPort -> D2PersonalSpaceActionService"},
            "e_sec": {"tenantIsolation": "TenantIsolationGuard.requireTenantId()", "permissions": ["workbench:personal:list", "workbench:personal:save"]},
            "e_trace": {"outboxTable": "sys_event_outbox", "events": ["D2PersonalSummaryGenerated"], "idempotency": "(tenant_id, request_key)"},
        },
    )
