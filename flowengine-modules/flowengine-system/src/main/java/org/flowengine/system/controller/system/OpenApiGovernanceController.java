package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.OpenApiGovernanceActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 开放接口 API Key 生命周期治理。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/open/api/keys")
public class OpenApiGovernanceController {

    private final OpenApiGovernanceActionPort port;

    @SaCheckPermission("system:client:edit")
    @PostMapping
    public R<Map<String, Object>> issue(@RequestBody Map<String, Object> body) {
        Integer days = body.get("expireDays") == null ? null : Integer.valueOf(String.valueOf(body.get("expireDays")));
        return R.ok(port.issue(body.get("name") == null ? null : String.valueOf(body.get("name")), days));
    }

    @SaCheckPermission("system:client:edit")
    @PostMapping("/{keyId}/rotate")
    public R<Map<String, Object>> rotate(@PathVariable Long keyId) {
        return R.ok(port.rotate(keyId));
    }

    @SaCheckPermission("system:client:edit")
    @DeleteMapping("/{keyId}")
    public R<Map<String, Object>> revoke(@PathVariable Long keyId) {
        return R.ok(port.revoke(keyId));
    }
}