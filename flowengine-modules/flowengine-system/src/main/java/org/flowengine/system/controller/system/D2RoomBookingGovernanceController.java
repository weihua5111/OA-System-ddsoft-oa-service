package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.service.D2RoomBookingActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** D2-05-02 真双轨 API：复用既有业务权限码，委派确定性领域服务。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d2/roombooking")
public class D2RoomBookingGovernanceController {

    private final D2RoomBookingActionPort port;

    @SaCheckPermission("reservation:workbench:view")
    @GetMapping("/list")
    public R<List<SysD2AiProjection>> list(@RequestParam(required = false) String status) {
        return R.ok(port.query(status));
    }

    @SaCheckPermission("reservation:order:reschedule")
    @PostMapping("/save")
    public R<Map<String, Object>> save(@RequestBody Map<String, Object> body) {
        return R.ok(port.save(str(body.get("bizKey")), str(body.get("payloadJson")), str(body.get("requestKey"))));
    }

    @SaCheckPermission("reservation:order:reschedule")
    @PostMapping("/book-room")
    public R<Map<String, Object>> bookRoom(@RequestBody Map<String, Object> body) {
        return R.ok(port.bookRoom(str(body.get("roomId")), str(body.get("date")), str(body.get("startAt")), str(body.get("endAt")), str(body.get("requestKey"))));
    }

    private String str(Object value) { return value == null ? null : String.valueOf(value); }
    private Long longNum(Object value) {
        return value == null ? null : (value instanceof Number n ? n.longValue() : Long.valueOf(String.valueOf(value)));
    }
}
