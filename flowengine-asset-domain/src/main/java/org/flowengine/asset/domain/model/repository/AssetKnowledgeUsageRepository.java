package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetKnowledgeUsage;
import org.flowengine.asset.domain.model.query.KnowledgeUsageQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetKnowledgeUsageRepository {

    AssetKnowledgeUsage save(AssetKnowledgeUsage entity);

    Optional<AssetKnowledgeUsage> findById(String tenantId, Long id);

    List<AssetKnowledgeUsage> findByKnowledgeId(String tenantId, Long knowledgeId);

    PageResult<AssetKnowledgeUsage> selectPage(String tenantId, int pageNum, int pageSize, KnowledgeUsageQuery query);
}
