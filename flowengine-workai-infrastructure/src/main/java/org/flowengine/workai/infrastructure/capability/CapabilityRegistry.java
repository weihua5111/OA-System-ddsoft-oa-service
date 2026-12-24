package org.flowengine.workai.infrastructure.capability;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.stereotype.Component;

/** 启动即冻结的能力注册表：code 唯一、格式合法；后注册者覆盖同 code 视为配置错误直接失败。 */
@Component
public class CapabilityRegistry {

    private final Map<String, WaCapabilityHandler> handlers;

    public CapabilityRegistry(List<WaCapabilityHandler> beans) {
        Map<String, WaCapabilityHandler> map = new LinkedHashMap<>();
        for (WaCapabilityHandler handler : beans) {
            if (!AiRules.isValidCapabilityCode(handler.code())) {
                throw new IllegalStateException("能力编码不合法（需字母开头、仅字母数字下划线点横线）: " + handler.code());
            }
            if (map.putIfAbsent(handler.code(), handler) != null) {
                throw new IllegalStateException("能力编码重复: " + handler.code());
            }
        }
        this.handlers = Collections.unmodifiableMap(map);
    }

    public List<WaCapabilityHandler> all() {
        return List.copyOf(handlers.values());
    }

    public WaCapabilityHandler find(String code) {
        return code == null ? null : handlers.get(code);
    }
}