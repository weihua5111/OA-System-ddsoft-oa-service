"""Verifier for D2-06-01 IM 消息与敏感拦截."""
from pathlib import Path

from verify_d2_common import verify_d2_task


def verify_d220701(root: Path) -> tuple[bool, str]:
    return verify_d2_task(
        root,
        task="D2-06-01",
        feature_id="D2-IM",
        migration="V20270122_07__im.sql",
        entity="SysD2ImMessage.java",
        mapper="SysD2ImMessageMapper.java",
        port="D2ImActionPort.java",
        service="D2ImActionService.java",
        controller="D2ImGovernanceController.java",
        test_class="D2ImActionServiceTest",
        service_tokens=['D2_IM_SENSITIVE_BLOCKED', 'draftReply', 'SENSITIVE', 'requirePermission', 'appendEvent', 'byRequestKey'],
        controller_tokens=['/list', '/save', 'D2ImActionPort', '@SaCheckPermission', '/draft-reply', 'draftReply'],
        migration_tokens=['sys_im', 'tenant_id', 'owner_id', 'biz_key', 'status', 'request_key', 'uk_im_req'],
        evidence={
            "e_e2e": {"task": "D2-06-01", "governanceEndpoints": ["/d2/im/list", "/d2/im/save"]},
            "e_parity": {"sharedPort": "D2ImGovernanceController -> D2ImActionPort -> D2ImActionService"},
            "e_sec": {"tenantIsolation": "TenantIsolationGuard.requireTenantId()", "permissions": ["workbench:im:list", "workbench:im:save"]},
            "e_trace": {"outboxTable": "sys_event_outbox", "events": ["D2ImReplyDrafted"], "idempotency": "(tenant_id, request_key)"},
        },
    )
