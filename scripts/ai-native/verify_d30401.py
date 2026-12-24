"""D3-04-01 verifier: AVUE 配置/绑定/数据/字段迁移/自由流/元数据."""
from pathlib import Path

from verify_d3_common import verify_d3_task


def verify_d30401(root: Path) -> tuple[bool, str]:
    return verify_d3_task(
        root,
        task="D3-04-01",
        feature_id="D3-AVUE-CONFIG",
        migration="V20270131_07__d3_avue_config.sql",
        entity="D3AvueConfig.java",
        mapper="D3AvueConfigMapper.java",
        port="D3AvueConfigActionPort.java",
        service="D3AvueConfigActionService.java",
        controller="D3AvueConfigGovernanceController.java",
        test_class="D3AvueConfigActionServiceTest",
        service_tokens=["D3_AVUE_MIGRATION_INVALID", "D3AvueConfigSaved", "extends AbstractD3SliceService", "permQuery()", "guardSave(", "guardAct(", "stateTransitions("],
        controller_tokens=["/d3/avue-config", "@SaCheckPermission", "D3AvueConfigActionPort", "/save", "/act"],
        migration_tokens=["sys_d3_avue_config", "tenant_id", "biz_key", "uk_d3_avue_config_req"],
        invariant="字段迁移须提供 from/to 映射并留存 before 快照以支持回滚",
        events=["D3AvueConfigSaved", "D3AvueFieldMigrated", "D3AvueRolledBack"],
        route="/d3/avue-config",
    )
