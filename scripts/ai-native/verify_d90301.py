"""D9-03-01 verifier: payment order, callback, reconciliation and HITL refund."""
from pathlib import Path

from verify_d9_common import verify_d9_task

SYSTEM = "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"


def verify_d90301(root: Path) -> tuple[bool, str]:
    return verify_d9_task(
        root,
        task="D9-03-01",
        feature_id="D9-PAYMENT-GOVERNANCE",
        migration="V20270205_03__d9_payment_governance.sql",
        files=[
            f"{SYSTEM}/domain/SysD9PaymentOrder.java",
            f"{SYSTEM}/domain/SysD9PaymentCallback.java",
            f"{SYSTEM}/domain/SysD9Reconciliation.java",
            f"{SYSTEM}/mapper/SysD9PaymentOrderMapper.java",
            f"{SYSTEM}/mapper/SysD9PaymentCallbackMapper.java",
            f"{SYSTEM}/mapper/SysD9ReconciliationMapper.java",
            f"{SYSTEM}/service/D9PaymentActionPort.java",
            f"{SYSTEM}/service/impl/D9PaymentActionService.java",
            f"{SYSTEM}/controller/system/D9PaymentController.java",
        ],
        tokens={
            "D9PaymentActionService.java": ["D9_PAYMENT_AI_FUNDS_FORBIDDEN", "D9_PAYMENT_HITL_REQUIRED",
                                            "support.verifyHmac", "D9PaymentRefundApproved"],
            "D9PaymentController.java": ["@SaCheckPermission", "/d9/payment"],
            "V20270205_03__d9_payment_governance.sql": ["sys_d9_payment_order",
                                                        "sys_d9_payment_callback", "sys_d9_reconciliation"],
        },
        require_perf=True,
    )


if __name__ == "__main__":
    ok, msg = verify_d90301(Path(__file__).resolve().parents[2])
    print(("PASS " if ok else "FAIL ") + msg)
    raise SystemExit(0 if ok else 1)
