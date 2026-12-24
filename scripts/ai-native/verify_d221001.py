"""Verifier for D2-09-01 信息中心与内容安全."""
from pathlib import Path

from verify_d2_common import verify_d2_task


def verify_d221001(root: Path) -> tuple[bool, str]:
    return verify_d2_task(
        root,
        task="D2-09-01",
        feature_id="D2-INFO-CONTENT",
        migration="V20270122_10__info_content.sql",
        entity="SysD2InfoContent.java",
        mapper="SysD2InfoContentMapper.java",
        port="D2InfoContentActionPort.java",
        service="D2InfoContentActionService.java",
        controller="D2InfoContentGovernanceController.java",
        test_class="D2InfoContentActionServiceTest",
        service_tokens=['D2_INFO_XSS_BLOCKED', 'aiDraft', 'XSS', 'requirePermission', 'appendEvent', 'byRequestKey'],
        controller_tokens=['/list', '/save', 'D2InfoContentActionPort', '@SaCheckPermission', '/ai-draft', 'aiDraft'],
        migration_tokens=['sys_info_content', 'tenant_id', 'owner_id', 'biz_key', 'status', 'request_key', 'uk_info_content_req'],
        evidence={
            "e_e2e": {"task": "D2-09-01", "governanceEndpoints": ["/d2/info-content/list", "/d2/info-content/save"]},
            "e_parity": {"sharedPort": "D2InfoContentGovernanceController -> D2InfoContentActionPort -> D2InfoContentActionService"},
            "e_sec": {"tenantIsolation": "TenantIsolationGuard.requireTenantId()", "permissions": ["workbench:info:list", "workbench:info:save"]},
            "e_trace": {"outboxTable": "sys_event_outbox", "events": ["D2InfoAiDrafted"], "idempotency": "(tenant_id, request_key)"},
        },
    )
