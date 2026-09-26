package org.flowengine.studio.infrastructure.ai;

import org.flowengine.studio.domain.ai.AiProvider;
import org.flowengine.studio.domain.ai.AiProviderException;
import org.flowengine.studio.domain.ai.AiProviderRegistry;
import org.flowengine.studio.domain.ai.AiProviderType;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 按协议类型注册 Provider；同类型只允许一个实现。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
@Component
public class DefaultAiProviderRegistry implements AiProviderRegistry {

    private final Map<AiProviderType, AiProvider> providers = new EnumMap<>(AiProviderType.class);

    public DefaultAiProviderRegistry(List<AiProvider> providerList) {
        for (AiProvider provider : providerList) {
            AiProvider previous = providers.put(provider.type(), provider);
            if (previous != null) {
                throw new IllegalStateException("重复注册 AI Provider: " + provider.type());
            }
        }
    }

    @Override
    public AiProvider require(AiProviderType type) {
        AiProvider provider = providers.get(type);
        if (provider == null) {
            throw new AiProviderException("未找到协议适配器: " + type);
        }
        return provider;
    }
}
