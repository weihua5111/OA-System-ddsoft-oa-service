package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.Model;

import java.util.List;
import java.util.Optional;

public interface ModelRepository {

    Model save(Model model);

    Optional<Model> findById(Long id);

    List<Model> findAll(String tenantId, Long brandId, String keyword);

    Optional<Model> findByBrandAndCode(String tenantId, Long brandId, String modelCode);
}
