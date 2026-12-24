"""D3-03-01 verifier: SuperForm 配置/实例/协作/记录/表格."""
from pathlib import Path

from verify_d3_common import verify_d3_task


def verify_d30301(root: Path) -> tuple[bool, str]:
    return verify_d3_task(
        root,
        task="D3-03-01",
        feature_id="D3-SUPERFORM",
        migration="V20270131_06__d3_superform_inst.sql",
        entity="D3SuperFormInstance.java",
        mapper="D3SuperFormInstanceMapper.java",
        port="D3SuperFormInstanceActionPort.java",
        service="D3SuperFormInstanceActionService.java",
        controller="D3SuperFormInstanceGovernanceController.java",
        test_class="D3SuperFormInstanceActionServiceTest",
        service_tokens=["D3_SUPERFORM_VERSION_CONFLICT", "D3SuperFormSaved", "extends AbstractD3SliceService", "permQuery()", "guardSave(", "guardAct(", "stateTransitions("],
        controller_tokens=["/d3/superform", "@SaCheckPermission", "D3SuperFormInstanceActionPort", "/save", "/act"],
        migration_tokens=["sys_d3_superform_inst", "tenant_id", "biz_key", "uk_d3_superform_inst_req"],
        invariant="协作编辑带乐观锁版本校验，冲突拒绝覆盖，版本单调递增",
        events=["D3SuperFormSaved", "D3SuperFormCollaborated"],
        route="/d3/superform",
    )
