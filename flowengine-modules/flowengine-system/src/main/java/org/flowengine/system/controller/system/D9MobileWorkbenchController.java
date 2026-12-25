package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.D9MobileActionPort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 移动端/企微工作台 API：同源投影、企微票据验签与弱网同步确认。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d9/mobile")
public class D9MobileWorkbenchController {

    private final D9MobileActionPort port;

    @SaCheckPermission("system:mobile:query")
    @GetMapping("/workbench")
    public R<Map<String, Object>> workbench(@RequestParam(defaultValue = "MOBILE") String channel,
                                            @RequestParam String deviceId,
                                            @RequestParam(required = false) String entryType,
                                            @RequestParam(required = false) String syncCursor) {
        return R.ok(port.workbench(channel, deviceId, entryType, syncCursor));
    }

    @SaCheckPermission("system:mobile:query")
    @PostMapping("/wecom/verify")
    public R<Map<String, Object>> verifyWecomTicket(@RequestBody Map<String, Object> body) {
        return R.ok(port.verifyWecomTicket(str(body.get("ticket")), str(body.get("timestamp")),
                str(body.get("nonce")), str(body.get("signature")), str(body.get("secret"))));
    }

    @SaCheckPermission("system:mobile:edit")
    @PostMapping("/sync/ack")
    public R<Map<String, Object>> ackSync(@RequestBody Map<String, Object> body) {
        return R.ok(port.ackSync(str(body.get("deviceId")), str(body.get("syncCursor")),
                str(body.get("requestKey"))));
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
