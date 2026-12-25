"""D9-02-01 verifier: unified identity federation and challenge mapping."""
from pathlib import Path

from verify_d9_common import verify_d9_task

SYSTEM = "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"


def verify_d90201(root: Path) -> tuple[bool, str]:
    return verify_d9_task(
        root,
        task="D9-02-01",
        feature_id="D9-IDENTITY-FEDERATION",
        migration="V20270205_02__d9_identity_mapping.sql",
        files=[
            f"{SYSTEM}/domain/SysD9IdentityLink.java",
            f"{SYSTEM}/domain/SysD9LoginChallenge.java",
            f"{SYSTEM}/mapper/SysD9IdentityLinkMapper.java",
            f"{SYSTEM}/mapper/SysD9LoginChallengeMapper.java",
            f"{SYSTEM}/service/D9IdentityActionPort.java",
            f"{SYSTEM}/service/impl/D9IdentityActionService.java",
            f"{SYSTEM}/controller/system/D9IdentityController.java",
        ],
        tokens={
            "D9IdentityActionService.java": ["D9_CHALLENGE", "D9IdentityLinked", "support.sha256"],
            "D9IdentityController.java": ["@SaCheckPermission", "/d9/identity"],
            "V20270205_02__d9_identity_mapping.sql": ["sys_d9_identity_link", "sys_d9_login_challenge"],
        },
    )


if __name__ == "__main__":
    ok, msg = verify_d90201(Path(__file__).resolve().parents[2])
    print(("PASS " if ok else "FAIL ") + msg)
    raise SystemExit(0 if ok else 1)
