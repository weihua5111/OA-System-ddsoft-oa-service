"""Verifier for D2-05-02 会议室预约与冲突控制."""
from pathlib import Path

from verify_d2_common import verify_d2_task


def verify_d220601(root: Path) -> tuple[bool, str]:
    return verify_d2_task(
        root,
        task="D2-05-02",
        feature_id="D2-ROOM-BOOKING",
        migration="V20270122_06__room_booking.sql",
        entity="SysD2RoomBooking.java",
        mapper="SysD2RoomBookingMapper.java",
        port="D2RoomBookingActionPort.java",
        service="D2RoomBookingActionService.java",
        controller="D2RoomBookingGovernanceController.java",
        test_class="D2RoomBookingActionServiceTest",
        service_tokens=['D2_ROOM_CONFLICT', 'book', 'D2RoomBooked', 'requirePermission', 'appendEvent', 'byRequestKey'],
        controller_tokens=['/list', '/save', 'D2RoomBookingActionPort', '@SaCheckPermission', '/book', 'book'],
        migration_tokens=['sys_room_booking', 'tenant_id', 'owner_id', 'biz_key', 'status', 'request_key', 'uk_room_booking_req'],
        evidence={
            "e_e2e": {"task": "D2-05-02", "governanceEndpoints": ["/d2/room-booking/list", "/d2/room-booking/save"]},
            "e_parity": {"sharedPort": "D2RoomBookingGovernanceController -> D2RoomBookingActionPort -> D2RoomBookingActionService"},
            "e_sec": {"tenantIsolation": "TenantIsolationGuard.requireTenantId()", "permissions": ["workbench:roombooking:list", "workbench:roombooking:save"]},
            "e_trace": {"outboxTable": "sys_event_outbox", "events": ["D2RoomBooked"], "idempotency": "(tenant_id, request_key)"},
        },
    )
