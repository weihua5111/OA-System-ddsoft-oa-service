"""Verifier for D2-02-01 collab-task 任务生命周期."""
from pathlib import Path

from verify_d2_common import verify_d2_task


def verify_d220201(root: Path) -> tuple[bool, str]:
    return verify_d2_task(
        root,
        task="D2-02-01",
        feature_id="D2-COLLAB-TASK-LIFECYCLE",
        migration="V20270122_02__collab_task_lifecycle.sql",
        entity="SysD2CollabTaskLifecycle.java",
        mapper="SysD2CollabTaskLifecycleMapper.java",
        port="D2CollabTaskLifecycleActionPort.java",
        service="D2CollabTaskLifecycleActionService.java",
        controller="D2CollabTaskLifecycleGovernanceController.java",
        test_class="D2CollabTaskLifecycleActionServiceTest",
        service_tokens=['D2_TASK_STATE_INVALID', 'taskTransition', 'D2CollabTaskTransitioned', 'requirePermission', 'appendEvent', 'byRequestKey'],
        controller_tokens=['/list', '/save', 'D2CollabTaskLifecycleActionPort', '@SaCheckPermission', '/transition', 'taskTransition'],
        migration_tokens=['sys_collab_task_lifecycle', 'tenant_id', 'owner_id', 'biz_key', 'status', 'request_key', 'uk_collab_task_lifecycle_req'],
        evidence={
            "e_e2e": {"task": "D2-02-01", "governanceEndpoints": ["/d2/collab-task-lifecycle/list", "/d2/collab-task-lifecycle/save"]},
            "e_parity": {"sharedPort": "D2CollabTaskLifecycleGovernanceController -> D2CollabTaskLifecycleActionPort -> D2CollabTaskLifecycleActionService"},
            "e_sec": {"tenantIsolation": "TenantIsolationGuard.requireTenantId()", "permissions": ["workbench:task:list", "workbench:task:save"]},
            "e_trace": {"outboxTable": "sys_event_outbox", "events": ["D2CollabTaskTransitioned"], "idempotency": "(tenant_id, request_key)"},
        },
    )
