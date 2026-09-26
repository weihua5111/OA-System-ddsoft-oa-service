package org.flowengine.studio.domain.ai;

import java.util.List;
import java.util.Optional;

/**
 * AI 配置读写端口。
 * <p>
 * 环境变量默认值与数据库覆盖值的合并由基础设施实现；应用层只消费已经生效的配置。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public interface AiProviderConfigRepository {

    /** 返回当前租户启用的模型配置，顺序稳定。 */
    List<AiProviderConfig> findEnabled(String tenantId);

    /** 管理列表：含停用项，不含环境变量默认项的可删性语义由实现标注。 */
    List<AiProviderConfig> findAll(String tenantId);

    Optional<AiProviderConfig> findById(String tenantId, String id);

    /**
     * 新增或更新配置。
     *
     * @param replaceApiKey true 时写入 apiKey；false 时保留原密文
     */
    AiProviderConfig save(String tenantId, AiProviderConfig config, boolean replaceApiKey, String operator);

    void delete(String tenantId, String id);

    /** 启用状态切换；不触碰密钥。 */
    AiProviderConfig setEnabled(String tenantId, String id, boolean enabled, String operator);
}
