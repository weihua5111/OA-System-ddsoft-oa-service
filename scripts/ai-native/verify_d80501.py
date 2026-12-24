"""D8-05-01 verifier: unified knowledge asset, source trace, privacy and expiry."""
from pathlib import Path

from verify_d8_common import verify_d8_task


def verify_d80501(root: Path) -> tuple[bool, str]:
    return verify_d8_task(
        root,
        task="D8-05-01",
        feature_id="D8-KNOWLEDGE-POLICY",
        migration="V20270130_05__d8_knowledge_governance.sql",
        entity="SysD8KnowledgeGovernance.java",
        mapper="SysD8KnowledgeGovernanceMapper.java",
        port="D8KnowledgeActionPort.java",
        service="D8KnowledgeActionService.java",
        controller="D8KnowledgeGovernanceController.java",
        test_class="D8KnowledgeActionServiceTest",
        service_tokens=["D8_KNOWLEDGE_TRACE_REQUIRED", "D8_KNOWLEDGE_PRIVATE_DENIED", "D8_KNOWLEDGE_XSS_BLOCKED",
                        "D8KnowledgeDrafted", "D8KnowledgeRegistered", "D8KnowledgeExpired",
                        "sourceTrace", "visibility", "setExpiryAt", "requestKey"],
        controller_tokens=["@SaCheckPermission", "/d8/knowledge", "D8KnowledgeActionPort", "/draft", "/register", "/expire"],
        migration_tokens=["sys_d8_knowledge_governance", "source_id", "source_version", "source_trace", "visibility", "expiry_at"],
    )
