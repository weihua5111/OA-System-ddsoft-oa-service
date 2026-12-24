"""D3-07-01 verifier: 代码生成/数据查询/报表."""
from pathlib import Path

from verify_d3_common import verify_d3_task


def verify_d30701(root: Path) -> tuple[bool, str]:
    return verify_d3_task(
        root,
        task="D3-07-01",
        feature_id="D3-QUERY-DEF",
        migration="V20270131_11__d3_query_def.sql",
        entity="D3QueryDefinition.java",
        mapper="D3QueryDefinitionMapper.java",
        port="D3QueryDefinitionActionPort.java",
        service="D3QueryDefinitionActionService.java",
        controller="D3QueryDefinitionGovernanceController.java",
        test_class="D3QueryDefinitionActionServiceTest",
        service_tokens=["D3QuerySaved", "extends AbstractD3SliceService", "security.assertReadOnlySelect(", "permQuery()", "guardSave(", "guardAct(", "stateTransitions("],
        controller_tokens=["/d3/query-def", "@SaCheckPermission", "D3QueryDefinitionActionPort", "/save", "/act"],
        migration_tokens=["sys_d3_query_def", "tenant_id", "biz_key", "uk_d3_query_def_req"],
        invariant="AI 生成 SQL 须在沙箱校验为只读 SELECT 且人工确认后执行",
        events=["D3QuerySaved", "D3QueryExecuted"],
        route="/d3/query-def",
    )
