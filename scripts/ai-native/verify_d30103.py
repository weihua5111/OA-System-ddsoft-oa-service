"""D3-01-03 verifier: 流程 AI 节点、自然语言编排与仿真."""
from pathlib import Path

from verify_d3_common import verify_d3_task


def verify_d30103(root: Path) -> tuple[bool, str]:
    return verify_d3_task(
        root,
        task="D3-01-03",
        feature_id="D3-WF-AI-ORCH",
        migration="V20270131_03__d3_wf_ai_orch.sql",
        entity="D3WfAiOrchestration.java",
        mapper="D3WfAiOrchestrationMapper.java",
        port="D3WfAiOrchestrationActionPort.java",
        service="D3WfAiOrchestrationActionService.java",
        controller="D3WfAiOrchestrationGovernanceController.java",
        test_class="D3WfAiOrchestrationActionServiceTest",
        service_tokens=["D3_AI_PUBLISH_FORBIDDEN", "D3WfAiDrafted", "extends AbstractD3SliceService", "permQuery()", "guardSave(", "guardAct(", "stateTransitions("],
        controller_tokens=["/d3/wf-ai-orch", "@SaCheckPermission", "D3WfAiOrchestrationActionPort", "/save", "/act"],
        migration_tokens=["sys_d3_wf_ai_orch", "tenant_id", "biz_key", "uk_d3_wf_ai_orch_req"],
        invariant="AI 草案只能落 DRAFT，发布需人工确认且仿真通过，不绕过审批状态机",
        events=["D3WfAiDrafted", "D3WfAiSimulated", "D3WfAiPublished"],
        route="/d3/wf-ai-orch",
    )
