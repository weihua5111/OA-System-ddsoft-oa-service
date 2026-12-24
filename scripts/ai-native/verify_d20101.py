"""D2-01-01 verifier: workbench dual track, unified card source and AI-view pinning."""
from pathlib import Path

from verify_d2_common import verify_d2_task


def verify_d20101(root: Path) -> tuple[bool, str]:
    return verify_d2_task(
        root,
        task="D2-01-01",
        feature_id="D2-WORKBENCH-DUAL-TRACK",
        migration="V20270121_01__workbench_dual_track.sql",
        entity="SysWorkbenchLayout.java",
        mapper="SysWorkbenchLayoutMapper.java",
        port="WorkbenchActionPort.java",
        service="WorkbenchActionService.java",
        controller="WorkbenchGovernanceController.java",
        test_class="WorkbenchActionServiceTest",
        service_tokens=["D2_WORKBENCH_CARD_DENIED", "D2_WORKBENCH_MODE_INVALID", "WorkbenchLayoutSaved",
                        "WorkbenchAiViewPinned", "CARDS", "requirePermission", "byRequestKey", "appendEvent"],
        controller_tokens=["@SaCheckPermission", "/workbench", "WorkbenchActionPort", "/cards", "/layout", "/pin-ai-view"],
        migration_tokens=["sys_workbench_layout", "view_mode", "cards_json", "uk_workbench_layout_owner", "uk_workbench_layout_req"],
        evidence={
            "e_e2e": {
                "scenarios": ["save CLASSIC layout", "save AI view", "pin AI view to CLASSIC", "reset to default cards"],
                "classicEndpointsPreserved": ["GET /fe/home/panel/user", "POST /fe/home/panel"],
                "governanceEndpoints": ["GET /workbench/cards", "GET /workbench/layout", "POST /workbench/layout", "POST /workbench/pin-ai-view"],
            },
            "e_eval": {
                "scope": "AI 生成视图与卡片推荐评测",
                "unifiedCardSource": ["backlog", "calendar", "message", "quickApp", "aiSuggestion"],
            },
            "e_parity": {
                "sharedPort": "WorkbenchGovernanceController -> WorkbenchActionPort -> WorkbenchActionService",
                "cardSourceUnified": True,
                "classicLayoutCompat": True,
            },
            "e_sec": {
                "cardWhitelist": True,
                "unauthorizedComponentDenied": "D2_WORKBENCH_CARD_DENIED",
                "tenantIsolation": "TenantIsolationGuard.requireTenantId()",
                "permissionChecks": ["workbench:layout:list", "workbench:layout:save"],
            },
            "e_trace": {
                "outboxTable": "sys_event_outbox",
                "events": ["WorkbenchLayoutSaved", "WorkbenchAiViewPinned"],
                "idempotency": "(tenant_id, request_key)",
            },
        },
    )
