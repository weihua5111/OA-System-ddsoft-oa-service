"""D3-09-01 verifier: 桌面端与 Web 核心一致."""
from pathlib import Path

from verify_d3_common import verify_d3_task


def verify_d30901(root: Path) -> tuple[bool, str]:
    return verify_d3_task(
        root,
        task="D3-09-01",
        feature_id="D3-DESKTOP-SYNC",
        migration="V20270131_13__d3_desktop_sync.sql",
        entity="D3DesktopSync.java",
        mapper="D3DesktopSyncMapper.java",
        port="D3DesktopSyncActionPort.java",
        service="D3DesktopSyncActionService.java",
        controller="D3DesktopSyncGovernanceController.java",
        test_class="D3DesktopSyncActionServiceTest",
        service_tokens=["D3_DESKTOP_STATE_MISMATCH", "D3DesktopSynced", "extends AbstractD3SliceService", "permQuery()", "guardSave(", "guardAct(", "stateTransitions("],
        controller_tokens=["/d3/desktop-sync", "@SaCheckPermission", "D3DesktopSyncActionPort", "/save", "/act"],
        migration_tokens=["sys_d3_desktop_sync", "tenant_id", "biz_key", "uk_d3_desktop_sync_req"],
        invariant="桌面端与 Web 共用身份/状态口径，断网/弱网降级队列不丢状态，本地凭据不落库",
        events=["D3DesktopSynced", "D3DesktopDegraded"],
        route="/d3/desktop-sync",
    )
