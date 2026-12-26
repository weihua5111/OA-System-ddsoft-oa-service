"""Verifier for D2-07-01 公告/制度发布与版本."""
from pathlib import Path

from verify_d2_common import verify_d2_task


def verify_d220801(root: Path) -> tuple[bool, str]:
    return verify_d2_task(
        root,
        task="D2-07-01",
        feature_id="D2-NOTICE-POLICY",
        migration="V20270122_08__notice.sql",
        entity="SysD2NoticePolicy.java",
        mapper="SysD2NoticePolicyMapper.java",
        port="D2NoticeActionPort.java",
        service="D2NoticeActionService.java",
        controller="D2NoticeGovernanceController.java",
        test_class="D2NoticeActionServiceTest",
        service_tokens=['D2_NOTICE_VERSION_REQUIRED', 'publish', 'D2NoticePublished', 'requirePermission', 'appendEvent', 'byRequestKey'],
        controller_tokens=['/list', '/save', 'D2NoticeActionPort', '@SaCheckPermission', '/publish', 'publish'],
        migration_tokens=['sys_d2_notice_policy', 'tenant_id', 'owner_id', 'biz_key', 'status', 'request_key', 'uk_notice_req'],
        evidence={
            "e_e2e": {"task": "D2-07-01", "governanceEndpoints": ["/d2/notice/list", "/d2/notice/save"]},
            "e_parity": {"sharedPort": "D2NoticeGovernanceController -> D2NoticeActionPort -> D2NoticeActionService"},
            "e_sec": {"tenantIsolation": "TenantIsolationGuard.requireTenantId()", "permissions": ["workbench:notice:list", "workbench:notice:save"]},
            "e_trace": {"outboxTable": "sys_event_outbox", "events": ["D2NoticePublished"], "idempotency": "(tenant_id, request_key)"},
        },
    )
