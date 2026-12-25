package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.D9OpenPlatformActionPort;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** D9 开放平台治理 API：插件签名安装/升级/回滚、MCP/A2A 策略派发、Webhook 订阅。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d9/open")
public class D9OpenPlatformController {

    private final D9OpenPlatformActionPort port;

    @SaCheckPermission("system:client:edit")
    @PostMapping("/plugins/install")
    public R<Map<String, Object>> install(@RequestBody Map<String, Object> body) {
        return R.ok(port.installPlugin(str(body.get("pluginCode")), str(body.get("version")),
                str(body.get("manifest")), str(body.get("signature")), str(body.get("secret")),
                list(body.get("scopes")), str(body.get("requestKey"))));
    }

    @SaCheckPermission("system:client:edit")
    @PostMapping("/plugins/{pluginCode}/upgrade")
    public R<Map<String, Object>> upgrade(@PathVariable String pluginCode, @RequestBody Map<String, Object> body) {
        return R.ok(port.upgradePlugin(pluginCode, str(body.get("version")), str(body.get("manifest")),
                str(body.get("signature")), str(body.get("secret")), str(body.get("requestKey"))));
    }

    @SaCheckPermission("system:client:edit")
    @DeleteMapping("/plugins/{pluginCode}")
    public R<Map<String, Object>> uninstall(@PathVariable String pluginCode,
                                            @RequestBody(required = false) Map<String, Object> body) {
        return R.ok(port.uninstallPlugin(pluginCode, body == null ? null : str(body.get("requestKey"))));
    }

    @SaCheckPermission("system:client:edit")
    @PostMapping("/agents/register")
    public R<Map<String, Object>> registerAgent(@RequestBody Map<String, Object> body) {
        Integer quota = body.get("quotaPerMin") == null ? null : Integer.valueOf(str(body.get("quotaPerMin")));
        return R.ok(port.registerAgent(str(body.get("protocol")), str(body.get("agentId")),
                list(body.get("allowedActions")), quota, str(body.get("apiKey"))));
    }

    @SaCheckPermission("system:client:edit")
    @PostMapping("/mcp/invoke")
    public R<Map<String, Object>> invokeMcp(@RequestBody Map<String, Object> body) {
        return R.ok(port.invokeMcp(str(body.get("apiKey")), str(body.get("agentId")),
                str(body.get("action")), map(body.get("params"))));
    }

    @SaCheckPermission("system:client:edit")
    @PostMapping("/a2a/delegate")
    public R<Map<String, Object>> delegateA2a(@RequestBody Map<String, Object> body) {
        return R.ok(port.delegateA2a(str(body.get("apiKey")), str(body.get("agentId")),
                str(body.get("action")), map(body.get("params"))));
    }

    @SaCheckPermission("system:client:edit")
    @PostMapping("/webhooks/subscribe")
    public R<Map<String, Object>> subscribeWebhook(@RequestBody Map<String, Object> body) {
        return R.ok(port.subscribeWebhook(str(body.get("webhookId")), str(body.get("eventTypes")),
                str(body.get("targetUrl")), str(body.get("secret"))));
    }

    @SaCheckPermission("system:client:query")
    @GetMapping("/plugins")
    public R<Map<String, Object>> listPlugins() {
        return R.ok(port.listPlugins());
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> map(Object value) {
        return value instanceof Map ? (Map<String, Object>) value : Collections.emptyMap();
    }

    private List<String> list(Object value) {
        if (value instanceof List<?> items) {
            List<String> out = new ArrayList<>();
            for (Object item : items) {
                out.add(str(item));
            }
            return out;
        }
        String text = str(value);
        if (text == null || text.isBlank()) {
            return Collections.emptyList();
        }
        return List.of(text.split(","));
    }
}
