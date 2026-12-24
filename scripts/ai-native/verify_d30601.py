"""D3-06-01 verifier: Teable/低代码/超级业务/应用管理."""
from pathlib import Path

from verify_d3_common import verify_d3_task


def verify_d30601(root: Path) -> tuple[bool, str]:
    return verify_d3_task(
        root,
        task="D3-06-01",
        feature_id="D3-TEABLE-APP",
        migration="V20270131_10__d3_teable_app.sql",
        entity="D3TeableApp.java",
        mapper="D3TeableAppMapper.java",
        port="D3TeableAppActionPort.java",
        service="D3TeableAppActionService.java",
        controller="D3TeableAppGovernanceController.java",
        test_class="D3TeableAppActionServiceTest",
        service_tokens=["D3_TEABLE_FIELD_TYPE_INVALID", "D3TeableSaved", "extends AbstractD3SliceService", "permQuery()", "guardSave(", "guardAct(", "stateTransitions("],
        controller_tokens=["/d3/teable-app", "@SaCheckPermission", "D3TeableAppActionPort", "/save", "/act"],
        migration_tokens=["sys_d3_teable_app", "tenant_id", "biz_key", "uk_d3_teable_app_req"],
        invariant="记录字段类型严格校验（NUMBER/BOOLEAN/TEXT），AI 建表需人工确认",
        events=["D3TeableSaved", "D3TeableRecordChecked"],
        route="/d3/teable-app",
    )
