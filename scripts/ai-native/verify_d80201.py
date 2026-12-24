"""D8-02-01 verifier: community moderation, appeal and points audit."""
from pathlib import Path

from verify_d8_common import verify_d8_task


def verify_d80201(root: Path) -> tuple[bool, str]:
    return verify_d8_task(
        root,
        task="D8-02-01",
        feature_id="D8-COMMUNITY",
        migration="V20270130_02__d8_community_governance.sql",
        entity="SysD8CommunityGovernance.java",
        mapper="SysD8CommunityGovernanceMapper.java",
        port="D8CommunityActionPort.java",
        service="D8CommunityActionService.java",
        controller="D8CommunityGovernanceController.java",
        test_class="D8CommunityActionServiceTest",
        service_tokens=["D8_COMMUNITY_SUBJECT_INVALID", "D8_COMMUNITY_POINTS_INVALID", "SENSITIVE",
                        "D8CommunityModerated", "D8CommunityAppealRaised", "D8CommunityPointsAdjusted", "requestKey"],
        controller_tokens=["@SaCheckPermission", "/d8/community", "D8CommunityActionPort", "/moderate", "/appeal", "/points"],
        migration_tokens=["sys_d8_community_governance", "tenant_id", "risk_score", "points_delta", "request_key"],
    )
