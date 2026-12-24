"""Verifier for D2-10-02 学院/培训/考试."""
from pathlib import Path

from verify_d2_common import verify_d2_task


def verify_d221201(root: Path) -> tuple[bool, str]:
    return verify_d2_task(
        root,
        task="D2-10-02",
        feature_id="D2-EXAM-LEARNING",
        migration="V20270122_12__exam_learning.sql",
        entity="SysD2ExamRecord.java",
        mapper="SysD2ExamRecordMapper.java",
        port="D2ExamLearningActionPort.java",
        service="D2ExamLearningActionService.java",
        controller="D2ExamLearningGovernanceController.java",
        test_class="D2ExamLearningActionServiceTest",
        service_tokens=['D2_EXAM_ALREADY_SUBMITTED', 'submit', 'D2ExamSubmitted', 'requirePermission', 'appendEvent', 'byRequestKey'],
        controller_tokens=['/list', '/save', 'D2ExamLearningActionPort', '@SaCheckPermission', '/submit', 'submit'],
        migration_tokens=['sys_exam_learning', 'tenant_id', 'owner_id', 'biz_key', 'status', 'request_key', 'uk_exam_learning_req'],
        evidence={
            "e_e2e": {"task": "D2-10-02", "governanceEndpoints": ["/d2/exam-learning/list", "/d2/exam-learning/save"]},
            "e_parity": {"sharedPort": "D2ExamLearningGovernanceController -> D2ExamLearningActionPort -> D2ExamLearningActionService"},
            "e_sec": {"tenantIsolation": "TenantIsolationGuard.requireTenantId()", "permissions": ["workbench:exam:list", "workbench:exam:save"]},
            "e_trace": {"outboxTable": "sys_event_outbox", "events": ["D2ExamSubmitted"], "idempotency": "(tenant_id, request_key)"},
        },
    )
