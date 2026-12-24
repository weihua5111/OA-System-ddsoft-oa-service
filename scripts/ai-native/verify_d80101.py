"""D8-01-01 verifier: information center/news/announcement/carousel/column governance."""
from pathlib import Path

from verify_d8_common import verify_d8_task


def verify_d80101(root: Path) -> tuple[bool, str]:
    return verify_d8_task(
        root,
        task="D8-01-01",
        feature_id="D8-CONTENT-CENTER",
        migration="V20270130_01__d8_content_governance.sql",
        entity="SysD8ContentGovernance.java",
        mapper="SysD8ContentGovernanceMapper.java",
        port="D8ContentActionPort.java",
        service="D8ContentActionService.java",
        controller="D8ContentGovernanceController.java",
        test_class="D8ContentActionServiceTest",
        service_tokens=["D8_CONTENT_AI_PUBLISH_FORBIDDEN", "D8_CONTENT_XSS_BLOCKED", "D8ContentDrafted",
                        "D8ContentPublished", "D8ContentRejected", "requestKey", "support.appendEvent"],
        controller_tokens=["@SaCheckPermission", "/d8/content", "D8ContentActionPort", "/draft", "/review"],
        migration_tokens=["sys_d8_content_governance", "tenant_id", "request_key", "status", "origin"],
    )
