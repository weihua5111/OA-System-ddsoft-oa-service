package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.ClientReleaseActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 客户端发布 Action：传统发布页与 Agent 共用。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/client/release")
public class ClientReleaseController {

    private final ClientReleaseActionPort port;

    @SaCheckPermission("system:client:edit")
    @PostMapping
    public R<Map<String, Object>> publish(@RequestBody Map<String, Object> body) {
        return R.ok(port.publish(body));
    }

    @SaCheckPermission("system:client:edit")
    @PostMapping("/{releaseId}/rollback")
    public R<Map<String, Object>> rollback(@PathVariable Long releaseId) {
        return R.ok(port.rollback(releaseId));
    }

    /** 客户端更新检查：需登录，AI/普通用户同口径。 */
    @SaCheckPermission("system:client:list")
    @GetMapping("/resolve")
    public R<Map<String, Object>> resolve(@RequestParam String clientId,
                                          @RequestParam(required = false) String currentVersion,
                                          @RequestParam(required = false) String deviceId) {
        return R.ok(port.resolve(clientId, currentVersion, deviceId));
    }
}
