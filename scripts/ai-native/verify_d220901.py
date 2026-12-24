"""Verifier for D2-08-01 文件库与共享权限."""
from pathlib import Path

from verify_d2_common import verify_d2_task


def verify_d220901(root: Path) -> tuple[bool, str]:
    return verify_d2_task(
        root,
        task="D2-08-01",
        feature_id="D2-FILE-ASSET",
        migration="V20270122_09__file_asset.sql",
        entity="SysD2FileAsset.java",
        mapper="SysD2FileAssetMapper.java",
        port="D2FileAssetActionPort.java",
        service="D2FileAssetActionService.java",
        controller="D2FileAssetGovernanceController.java",
        test_class="D2FileAssetActionServiceTest",
        service_tokens=['D2_FILE_SHARE_DENIED', 'share', 'D2FileShared', 'requirePermission', 'appendEvent', 'byRequestKey'],
        controller_tokens=['/list', '/save', 'D2FileAssetActionPort', '@SaCheckPermission', '/share', 'share'],
        migration_tokens=['sys_file_asset', 'tenant_id', 'owner_id', 'biz_key', 'status', 'request_key', 'uk_file_asset_req'],
        evidence={
            "e_e2e": {"task": "D2-08-01", "governanceEndpoints": ["/d2/file-asset/list", "/d2/file-asset/save"]},
            "e_parity": {"sharedPort": "D2FileAssetGovernanceController -> D2FileAssetActionPort -> D2FileAssetActionService"},
            "e_sec": {"tenantIsolation": "TenantIsolationGuard.requireTenantId()", "permissions": ["workbench:file:list", "workbench:file:save"]},
            "e_trace": {"outboxTable": "sys_event_outbox", "events": ["D2FileShared"], "idempotency": "(tenant_id, request_key)"},
        },
    )
