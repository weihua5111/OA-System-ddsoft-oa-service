"""D9-01-01 verifier: mobile/WeCom workbench backend governance."""
from pathlib import Path

from verify_d9_common import verify_d9_task

SYSTEM = "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"


def verify_d90101(root: Path) -> tuple[bool, str]:
    return verify_d9_task(
        root,
        task="D9-01-01",
        feature_id="D9-MOBILE-WORKBENCH",
        migration="V20270205_01__d9_mobile_workbench.sql",
        files=[
            f"{SYSTEM}/domain/SysD9MobileWorkbench.java",
            f"{SYSTEM}/domain/SysD9ReplayGuard.java",
            f"{SYSTEM}/mapper/SysD9MobileWorkbenchMapper.java",
            f"{SYSTEM}/mapper/SysD9ReplayGuardMapper.java",
            f"{SYSTEM}/service/D9MobileActionPort.java",
            f"{SYSTEM}/service/impl/D9MobileActionService.java",
            f"{SYSTEM}/controller/system/D9MobileWorkbenchController.java",
        ],
        tokens={
            "D9MobileActionService.java": ["D9_REPLAY_DETECTED", "D9MobileSynced", "support.requirePermission"],
            "D9MobileWorkbenchController.java": ["@SaCheckPermission", "/d9/mobile"],
            "V20270205_01__d9_mobile_workbench.sql": ["sys_d9_mobile_workbench", "sys_d9_replay_guard", "request_key"],
        },
        require_perf=True,
    )


if __name__ == "__main__":
    ok, msg = verify_d90101(Path(__file__).resolve().parents[2])
    print(("PASS " if ok else "FAIL ") + msg)
    raise SystemExit(0 if ok else 1)
