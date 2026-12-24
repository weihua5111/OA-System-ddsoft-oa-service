"""D8-04-01 verifier: learning/exam AI grading, human review and anti-cheat."""
from pathlib import Path

from verify_d8_common import verify_d8_task


def verify_d80401(root: Path) -> tuple[bool, str]:
    return verify_d8_task(
        root,
        task="D8-04-01",
        feature_id="D8-EXAM-LEARNING",
        migration="V20270130_04__d8_exam_governance.sql",
        entity="SysD8ExamGovernance.java",
        mapper="SysD8ExamGovernanceMapper.java",
        port="D8ExamActionPort.java",
        service="D8ExamActionService.java",
        controller="D8ExamGovernanceController.java",
        test_class="D8ExamActionServiceTest",
        service_tokens=["D8_EXAM_SCORE_INVALID", "D8_EXAM_SHEET_FLAGGED", "D8_EXAM_SCORE_ALREADY_PUBLISHED",
                        "D8ExamAiGraded", "D8ExamScorePublished", "D8ExamAntiCheatFlagged", "scoreDelta", "requestKey"],
        controller_tokens=["@SaCheckPermission", "/d8/exam", "D8ExamActionPort", "/ai-grade", "/review", "/cheat-flag"],
        migration_tokens=["sys_d8_exam_governance", "ai_score", "human_score", "score_delta", "anti_cheat_flag", "uk_d8_exam_publish"],
    )
