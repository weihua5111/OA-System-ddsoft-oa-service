package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.impl.FaultInjectionService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 故障注入控制端点（GS-02 WP-6）：默认不注册，仅 {@code flowengine.fault-injection.enabled=true} 时启用。
 * 端点：POST /ops/fault-injection/{type}、DELETE /ops/fault-injection/{type}、GET /ops/fault-injection。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/ops/fault-injection")
@ConditionalOnProperty(name = "flowengine.fault-injection.enabled", havingValue = "true", matchIfMissing = false)
public class FaultInjectionController {

    private final FaultInjectionService faultInjectionService;

    /**
     * 激活注入。请求体可选：{"ttlSec":300, "params":{...}} 或直接把参数放顶层（如 {"injectedLatencyMs":500}）。
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/{type}")
    public R<Map<String, Object>> activate(@PathVariable String type, @RequestBody(required = false) Map<String, Object> body) {
        Integer ttlSec = null;
        Map<String, Object> params = new LinkedHashMap<>();
        if (body != null) {
            Object ttl = body.containsKey("ttlSec") ? body.get("ttlSec") : body.get("ttlSeconds");
            if (ttl != null) {
                try {
                    ttlSec = Integer.valueOf(String.valueOf(ttl).trim());
                } catch (NumberFormatException ignored) {
                    ttlSec = null;
                }
            }
            Object nested = body.get("params");
            if (nested instanceof Map<?, ?> m) {
                for (Map.Entry<?, ?> e : m.entrySet()) {
                    if (e.getKey() != null) {
                        params.put(String.valueOf(e.getKey()), e.getValue());
                    }
                }
            }
            for (Map.Entry<String, Object> e : body.entrySet()) {
                String k = e.getKey();
                if (k == null || "ttlSec".equals(k) || "ttlSeconds".equals(k) || "params".equals(k)) {
                    continue;
                }
                params.put(k, e.getValue());
            }
        }
        return R.ok(faultInjectionService.activate(type, params, ttlSec));
    }

    @SaCheckPermission("system:config:edit")
    @DeleteMapping("/{type}")
    public R<Map<String, Object>> deactivate(@PathVariable String type) {
        return R.ok(faultInjectionService.deactivate(type));
    }

    @SaCheckPermission("system:config:edit")
    @GetMapping
    public R<Map<String, Object>> status() {
        return R.ok(faultInjectionService.status());
    }
}
