"""D3-02-01 verifier: 表单设计/应用/数据/字段生命周期."""
from pathlib import Path

from verify_d3_common import verify_d3_task


def verify_d30201(root: Path) -> tuple[bool, str]:
    return verify_d3_task(
        root,
        task="D3-02-01",
        feature_id="D3-FORM-DESIGN",
        migration="V20270131_04__d3_form_design.sql",
        entity="D3FormDesign.java",
        mapper="D3FormDesignMapper.java",
        port="D3FormDesignActionPort.java",
        service="D3FormDesignActionService.java",
        controller="D3FormDesignGovernanceController.java",
        test_class="D3FormDesignActionServiceTest",
        service_tokens=["D3_FORM_SCHEMA_INVALID", "D3FormDrafted", "extends AbstractD3SliceService", "permQuery()", "guardSave(", "guardAct(", "stateTransitions("],
        controller_tokens=["/d3/form-design", "@SaCheckPermission", "D3FormDesignActionPort", "/save", "/act"],
        migration_tokens=["sys_d3_form_design", "tenant_id", "biz_key", "uk_d3_form_design_req"],
        invariant="表单 schema 字段唯一且带类型，AI 草案需校验试用，发布后字段版本可追踪",
        events=["D3FormDrafted", "D3FormPublished"],
        route="/d3/form-design",
    )
