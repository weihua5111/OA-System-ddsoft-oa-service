package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.Label;

import java.util.List;
import java.util.Optional;

public interface LabelRepository {

    Label save(Label label);

    Optional<Label> findById(Long id);

    List<Label> findByAssetId(String tenantId, Long assetId);

    Optional<Label> findActivePrimary(String tenantId, Long assetId);

    void invalidate(String tenantId, Long id, Long operator);
}
