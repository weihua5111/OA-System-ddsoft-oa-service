package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetItsCiRelation;
import org.flowengine.domain.model.common.PageResult;

import org.flowengine.asset.domain.model.query.ItsCiRelationQuery;

import java.util.List;
import java.util.Optional;

public interface AssetItsCiRelationRepository {

    AssetItsCiRelation save(AssetItsCiRelation entity);

    Optional<AssetItsCiRelation> findById(String tenantId, Long id);

    PageResult<AssetItsCiRelation> selectPage(String tenantId, int pageNum, int pageSize, ItsCiRelationQuery query);
    java.util.List<AssetItsCiRelation> findAll(String tenantId);
    java.util.List<AssetItsCiRelation> findByFromAssetId(String tenantId, Long assetId);
}
