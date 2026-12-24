"""D3-05-02 verifier: Studio AI 生成/编辑/发布/代码导出."""
from pathlib import Path

from verify_d3_common import verify_d3_task


def verify_d30502(root: Path) -> tuple[bool, str]:
    return verify_d3_task(
        root,
        task="D3-05-02",
        feature_id="D3-STUDIO-AI",
        migration="V20270131_09__d3_studio_ai_gen.sql",
        entity="D3StudioAiGen.java",
        mapper="D3StudioAiGenMapper.java",
        port="D3StudioAiGenActionPort.java",
        service="D3StudioAiGenActionService.java",
        controller="D3StudioAiGenGovernanceController.java",
        test_class="D3StudioAiGenActionServiceTest",
        service_tokens=["D3_STUDIO_AI_APPLY_FORBIDDEN", "D3StudioAiGenerated", "extends AbstractD3SliceService", "permQuery()", "guardSave(", "guardAct(", "stateTransitions("],
        controller_tokens=["/d3/studio-ai", "@SaCheckPermission", "D3StudioAiGenActionPort", "/save", "/act"],
        migration_tokens=["sys_d3_studio_ai_gen", "tenant_id", "biz_key", "uk_d3_studio_ai_gen_req"],
        invariant="AI 生成只落 DRAFT，应用需人工确认且可回退确定性组件，注入拦截",
        events=["D3StudioAiGenerated", "D3StudioAiApplied"],
        route="/d3/studio-ai",
    )
