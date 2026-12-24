"""D3-05-01 verifier: Studio 项目/页面/画布/组件/模板/素材."""
from pathlib import Path

from verify_d3_common import verify_d3_task


def verify_d30501(root: Path) -> tuple[bool, str]:
    return verify_d3_task(
        root,
        task="D3-05-01",
        feature_id="D3-STUDIO-PROJECT",
        migration="V20270131_08__d3_studio_project.sql",
        entity="D3StudioProject.java",
        mapper="D3StudioProjectMapper.java",
        port="D3StudioProjectActionPort.java",
        service="D3StudioProjectActionService.java",
        controller="D3StudioProjectGovernanceController.java",
        test_class="D3StudioProjectActionServiceTest",
        service_tokens=["D3_STUDIO_XSS_BLOCKED", "D3StudioSaved", "extends AbstractD3SliceService", "permQuery()", "guardSave(", "guardAct(", "stateTransitions("],
        controller_tokens=["/d3/studio-project", "@SaCheckPermission", "D3StudioProjectActionPort", "/save", "/act"],
        migration_tokens=["sys_d3_studio_project", "tenant_id", "biz_key", "uk_d3_studio_project_req"],
        invariant="页面/脚本内容拦截 XSS 与内联事件，版本快照可回滚",
        events=["D3StudioSaved", "D3StudioRolledBack"],
        route="/d3/studio-project",
    )
