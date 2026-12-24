package org.flowengine.workai.infrastructure.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.workai.domain.model.WaProviderConfig;
import org.flowengine.workai.domain.model.ai.AiModels.ModelConnection;
import org.flowengine.workai.domain.port.AiModelAgentRepository;
import org.flowengine.workai.domain.port.WaProviderCatalog;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * 库表优先的模型目录：后台配置了可用模型就用库表数据，否则回退到 yml/环境变量配置。
 * 这样旧 /workai 对话链路无需改动即可自动使用新后台维护的模型。
 */
@Primary
@Component
public class WaDbFirstProviderCatalog implements WaProviderCatalog {

    private final AiModelAgentRepository repository;
    private final WaConfiguredProviderCatalog fallback;

    public WaDbFirstProviderCatalog(AiModelAgentRepository repository, WaConfiguredProviderCatalog fallback) {
        this.repository = repository;
        this.fallback = fallback;
    }

    @Override
    public List<WaProviderConfig> listEnabled() {
        List<WaProviderConfig> fromDb = fromDb();
        return fromDb.isEmpty() ? fallback.listEnabled() : fromDb;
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
        return all.stream().filter(c -> providerKey.equals(c.providerKey())).findFirst().or(() -> Optional.of(all.get(0)));
    }

    private List<WaProviderConfig> fromDb() {
        try {
            String tenantId = LoginHelper.isLogin() ? LoginHelper.getTenantId() : null;
            if (tenantId == null || tenantId.isBlank()) {
                return List.of();
            }
            List<ModelConnection> connections = repository.listConnections(tenantId, null, "CHAT", true);
            List<WaProviderConfig> result = new ArrayList<>();
            for (ModelConnection c : connections) {
                var provider = c.provider().provider();
                String apiKey = c.provider().apiKey();
                if (provider == null || apiKey == null || apiKey.isBlank() || c.model().modelKey() == null
                        || provider.baseUrl() == null || provider.baseUrl().isBlank()) {
                    continue;
                }
                result.add(new WaProviderConfig(provider.code(), provider.name(), provider.type(), provider.baseUrl(),
                        apiKey, c.model().modelKey(), c.model().displayName(), provider.timeoutSeconds(),
                        c.model().maxOutput() > 0 ? c.model().maxOutput() : provider.maxOutputTokens()));
            }
            return result;
        } catch (Exception e) {
            return List.of();
        }
    }
}