package org.flowengine.workai.infrastructure.ai.gateway;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.error.WaErrorCode;
import org.flowengine.workai.infrastructure.support.WaHttpSupport;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 协议注册表：按 provider.type 选择 {@link LlmProtocol} 实现。
 * 缺省/空值回落到 OPENAI_COMPATIBLE；未注册类型明确拒绝而不是静默走默认协议。
 */
@Component
public class LlmProtocolRegistry {

    public static final String DEFAULT_PROTOCOL = "OPENAI_COMPATIBLE";

    private final Map<String, LlmProtocol> protocols;

    @Autowired
    public LlmProtocolRegistry(List<LlmProtocol> protocols) {
        Map<String, LlmProtocol> map = new LinkedHashMap<>();
        if (protocols != null) {
            for (LlmProtocol protocol : protocols) {
                if (protocol != null && protocol.type() != null && !protocol.type().isBlank()) {
                    map.put(protocol.type().trim().toUpperCase(Locale.ROOT), protocol);
                }
            }
        }
        this.protocols = Map.copyOf(map);
    }

    public LlmProtocol resolve(String type) {
        String key = type == null || type.isBlank()
                ? DEFAULT_PROTOCOL
                : type.trim().toUpperCase(Locale.ROOT);
        // 历史数据与页面都写 OPENAI（页面表单项），协议实现注册的是 OPENAI_COMPATIBLE：
        // 两者是同一个兼容协议，此处统一规整，避免存量端点与新建端点连接测试必然失败。
        if ("OPENAI".equals(key)) {
            key = DEFAULT_PROTOCOL;
        }
        // Anthropic Messages 原生协议别名，便于页面/外部系统按服务端点形式填写
        if ("ANTHROPIC_MESSAGES".equals(key)) {
            key = AnthropicProtocol.TYPE;
        }
        LlmProtocol protocol = protocols.get(key);
        if (protocol == null) {
            String safeType = WaHttpSupport.truncate(WaHttpSupport.sanitizeMessage(type), 60);
            throw new WaChatException(WaErrorCode.AI_PROVIDER_UNCONFIGURED,
                    "暂不支持的模型协议：" + safeType + "（当前支持：" + String.join("/", protocols.keySet()) + "）");
        }
        return protocol;
    }

    public Set<String> supportedTypes() {
        return protocols.keySet();
    }
}
