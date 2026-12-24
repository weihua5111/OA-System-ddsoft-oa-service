"""D3-08-01 verifier: OA Office/OnlyOffice 文档/表格/演示/版本."""
from pathlib import Path

from verify_d3_common import verify_d3_task


def verify_d30801(root: Path) -> tuple[bool, str]:
    return verify_d3_task(
        root,
        task="D3-08-01",
        feature_id="D3-OFFICE-DOC",
        migration="V20270131_12__d3_office_doc.sql",
        entity="D3OfficeDocument.java",
        mapper="D3OfficeDocumentMapper.java",
        port="D3OfficeDocumentActionPort.java",
        service="D3OfficeDocumentActionService.java",
        controller="D3OfficeDocumentGovernanceController.java",
        test_class="D3OfficeDocumentActionServiceTest",
        service_tokens=["D3_OFFICE_SIGN_INVALID", "D3OfficeSaved", "extends AbstractD3SliceService", "permQuery()", "guardSave(", "guardAct(", "stateTransitions("],
        controller_tokens=["/d3/office-doc", "@SaCheckPermission", "D3OfficeDocumentActionPort", "/save", "/act"],
        migration_tokens=["sys_d3_office_doc", "tenant_id", "biz_key", "uk_d3_office_doc_req"],
        invariant="OnlyOffice 回调须校验签名，AI 修改需人工修订确认，版本递增可追溯",
        events=["D3OfficeSaved", "D3OfficeVersioned"],
        route="/d3/office-doc",
    )
