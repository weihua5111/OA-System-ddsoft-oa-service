package org.flowengine.workai.infrastructure.ai;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workai.domain.model.WaProviderConfig;
import org.flowengine.workai.domain.port.WaProviderCatalog;
import org.flowengine.workai.infrastructure.config.WorkAiProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 配置驱动的模型目录：把 yml/环境变量里的一个端点 + 若干模型名展开成可选列表。
 *
 * <p>「一个端点多个模型」是这类兼容网关的常见形态（同一 base-url + key 下可选
 * qwen3.8-flash / qwen3.8-max / glm-5.3 …），因此模型选择做实、供应商选择目前只有一组。
 * 将来 admin 在后台维护多组供应商时，换成读库的实现即可，接口层不用动。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WaConfiguredProviderCatalog implements WaProviderCatalog {

    private final WorkAiProperties properties;

    @Override
    public List<WaProviderConfig> listEnabled() {
        WorkAiProperties.Provider provider = properties.getProvider();
        if (!properties.isEnabled() || provider == null) {
            return List.of();
        }
        WaProviderConfig primary = toConfig(provider, provider.getModelKey(), provider.getModelLabel());
        // 三个必要项缺任意一个都视为「没配过」，不把半成品配置暴露给前端可选
        if (!primary.configured()) {
            log.debug("[WorkAi] 模型未配置齐全，跳过（baseUrl 是否为空={}, apiKey 是否为空={}, model 是否为空={}）",
                    provider.getBaseUrl() == null || provider.getBaseUrl().isBlank(),
                    provider.getApiKey() == null || provider.getApiKey().isBlank(),
                    provider.getModelKey() == null || provider.getModelKey().isBlank());
            return List.of();
        }
        List<WaProviderConfig> result = new ArrayList<>();
        result.add(primary);
        for (String extraModel : splitModels(provider.getExtraModels())) {
            if (extraModel.equalsIgnoreCase(provider.getModelKey())) {
                continue;
            }
            WaProviderConfig extra = toConfig(provider, extraModel, extraModel);
            if (extra.configured()) {
                result.add(extra);
            }
        }
        return List.copyOf(result);
    }

    @Override
    public Optional<WaProviderConfig> findByProviderKey(String providerKey) {
        List<WaProviderConfig> all = listEnabled();
        if (all.isEmpty()) {
            return Optional.empty();
        }
        if (providerKey == null || providerKey.isBlank()) {
            return Optional.of(all.get(0));
        }
        return all.stream().filter(config -> providerKey.equals(config.providerKey())).findFirst();
    }

    private WaProviderConfig toConfig(WorkAiProperties.Provider provider, String modelKey, String modelLabel) {
        String label = modelLabel == null || modelLabel.isBlank() ? modelKey : modelLabel;
        return new WaProviderConfig(
                provider.getKey(),
                provider.getDisplayName(),
                provider.getType(),
                provider.getBaseUrl(),
                provider.getApiKey(),
                modelKey,
                label,
                provider.getTimeoutSeconds(),
                provider.getMaxOutputTokens()
        );
    }

    private static List<String> splitModels(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> models = new ArrayList<>();
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                models.add(trimmed);
            }
        }
        return models;
    }
}
