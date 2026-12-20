package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetWebhookSub;
import org.flowengine.asset.domain.model.query.WebhookSubQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetWebhookSubRepository {

    AssetWebhookSub save(AssetWebhookSub entity);

    Optional<AssetWebhookSub> findById(String tenantId, Long id);

    List<AssetWebhookSub> findByStatus(String tenantId, String status);

    PageResult<AssetWebhookSub> selectPage(String tenantId, int pageNum, int pageSize, WebhookSubQuery query);
}
