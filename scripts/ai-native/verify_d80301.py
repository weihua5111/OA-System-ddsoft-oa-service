"""D8-03-01 verifier: Q&A AI draft labeling, duplicate detection and bounty settlement."""
from pathlib import Path

from verify_d8_common import verify_d8_task


def verify_d80301(root: Path) -> tuple[bool, str]:
    return verify_d8_task(
        root,
        task="D8-03-01",
        feature_id="D8-QA-BOUNTY",
        migration="V20270130_03__d8_qa_governance.sql",
        entity="SysD8QaGovernance.java",
        mapper="SysD8QaGovernanceMapper.java",
        port="D8QaActionPort.java",
        service="D8QaActionService.java",
        controller="D8QaGovernanceController.java",
        test_class="D8QaActionServiceTest",
        service_tokens=["D8_QA_XSS_BLOCKED", "D8_QA_BOUNTY_ALREADY_SETTLED", "D8QaDraftCreated",
                        "D8QaAnswerAdopted", "D8QaBountySettled", "aiLabel", "duplicateScore", "requestKey"],
        controller_tokens=["@SaCheckPermission", "/d8/qa", "D8QaActionPort", "/draft", "/adopt", "/duplicate-check"],
        migration_tokens=["sys_d8_qa_governance", "ai_generated", "ai_label", "duplicate_score", "bounty_points", "uk_d8_qa_settle"],
    )
