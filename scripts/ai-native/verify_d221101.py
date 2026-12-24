"""Verifier for D2-10-01 问答与社区."""
from pathlib import Path

from verify_d2_common import verify_d2_task


def verify_d221101(root: Path) -> tuple[bool, str]:
    return verify_d2_task(
        root,
        task="D2-10-01",
        feature_id="D2-QA-COMMUNITY",
        migration="V20270122_11__qa_community.sql",
        entity="SysD2QaPost.java",
        mapper="SysD2QaPostMapper.java",
        port="D2QaCommunityActionPort.java",
        service="D2QaCommunityActionService.java",
        controller="D2QaCommunityGovernanceController.java",
        test_class="D2QaCommunityActionServiceTest",
        service_tokens=['D2_QA_CONTENT_UNSAFE', 'aiAnswer', 'UNSAFE', 'requirePermission', 'appendEvent', 'byRequestKey'],
        controller_tokens=['/list', '/save', 'D2QaCommunityActionPort', '@SaCheckPermission', '/ai-answer', 'aiAnswer'],
        migration_tokens=['sys_qa_community', 'tenant_id', 'owner_id', 'biz_key', 'status', 'request_key', 'uk_qa_community_req'],
        evidence={
            "e_e2e": {"task": "D2-10-01", "governanceEndpoints": ["/d2/qa-community/list", "/d2/qa-community/save"]},
            "e_parity": {"sharedPort": "D2QaCommunityGovernanceController -> D2QaCommunityActionPort -> D2QaCommunityActionService"},
            "e_sec": {"tenantIsolation": "TenantIsolationGuard.requireTenantId()", "permissions": ["workbench:qa:list", "workbench:qa:save"]},
            "e_trace": {"outboxTable": "sys_event_outbox", "events": ["D2QaAiAnswerDrafted"], "idempotency": "(tenant_id, request_key)"},
        },
    )
