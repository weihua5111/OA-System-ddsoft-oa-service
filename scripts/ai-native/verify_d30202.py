"""D3-02-02 verifier: 表单权限/生命周期/报表/导入导出."""
from pathlib import Path

from verify_d3_common import verify_d3_task


def verify_d30202(root: Path) -> tuple[bool, str]:
    return verify_d3_task(
        root,
        task="D3-02-02",
        feature_id="D3-FORM-PERM",
        migration="V20270131_05__d3_form_field_perm.sql",
        entity="D3FormFieldPerm.java",
        mapper="D3FormFieldPermMapper.java",
        port="D3FormFieldPermActionPort.java",
        service="D3FormFieldPermActionService.java",
        controller="D3FormFieldPermGovernanceController.java",
        test_class="D3FormFieldPermActionServiceTest",
        service_tokens=["D3_FORM_FIELD_FORBIDDEN", "D3FormPermSaved", "extends AbstractD3SliceService", "permQuery()", "guardSave(", "guardAct(", "stateTransitions("],
        controller_tokens=["/d3/form-perm", "@SaCheckPermission", "D3FormFieldPermActionPort", "/save", "/act"],
        migration_tokens=["sys_d3_form_field_perm", "tenant_id", "biz_key", "uk_d3_form_field_perm_req"],
        invariant="导入导出列须在字段白名单内，AI 报表不越权",
        events=["D3FormPermSaved", "D3FormExportChecked"],
        route="/d3/form-perm",
    )
