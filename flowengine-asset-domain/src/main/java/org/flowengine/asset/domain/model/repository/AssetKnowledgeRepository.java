package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetKnowledge;
import org.flowengine.asset.domain.model.query.KnowledgeQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetKnowledgeRepository {

    AssetKnowledge save(AssetKnowledge entity);

    Optional<AssetKnowledge> findById(String tenantId, Long id);

    Optional<AssetKnowledge> findByCode(String tenantId, String code);

    List<AssetKnowledge> findByFaultCode(String tenantId, String faultCode);

    List<AssetKnowledge> findRecommended(String tenantId, String faultCode, int limit);

    PageResult<AssetKnowledge> selectPage(String tenantId, int pageNum, int pageSize, KnowledgeQuery query);
}
