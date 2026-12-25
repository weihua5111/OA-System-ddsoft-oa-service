"""D9-04-01 verifier: open platform, plugin market, MCP/A2A and webhook."""
from pathlib import Path

from verify_d9_common import verify_d9_task

SYSTEM = "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"


def verify_d90401(root: Path) -> tuple[bool, str]:
    return verify_d9_task(
        root,
        task="D9-04-01",
        feature_id="D9-OPEN-PLATFORM",
        migration="V20270205_04__d9_open_platform.sql",
        files=[
            f"{SYSTEM}/domain/SysD9OpenPlugin.java",
            f"{SYSTEM}/domain/SysD9OpenAgentLink.java",
            f"{SYSTEM}/domain/SysD9OpenWebhookSub.java",
            f"{SYSTEM}/mapper/SysD9OpenPluginMapper.java",
            f"{SYSTEM}/mapper/SysD9OpenAgentLinkMapper.java",
            f"{SYSTEM}/mapper/SysD9OpenWebhookSubMapper.java",
            f"{SYSTEM}/service/D9OpenPlatformActionPort.java",
            f"{SYSTEM}/service/impl/D9OpenPlatformActionService.java",
            f"{SYSTEM}/controller/system/D9OpenPlatformController.java",
        ],
        tokens={
            "D9OpenPlatformActionService.java": ["D9_PLUGIN_SIGNATURE_INVALID", "D9_OPEN_ACTION_FORBIDDEN",
                                                 "D9_WEBHOOK_URL_INVALID", "openApi.authenticate"],
            "D9OpenPlatformController.java": ["@SaCheckPermission", "/d9/open"],
            "V20270205_04__d9_open_platform.sql": ["sys_d9_open_plugin", "sys_d9_open_agent_link",
                                                   "sys_d9_open_webhook_sub"],
        },
    )


if __name__ == "__main__":
    ok, msg = verify_d90401(Path(__file__).resolve().parents[2])
    print(("PASS " if ok else "FAIL ") + msg)
    raise SystemExit(0 if ok else 1)
