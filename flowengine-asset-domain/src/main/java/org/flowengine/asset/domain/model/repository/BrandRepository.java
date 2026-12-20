package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.Brand;

import java.util.List;
import java.util.Optional;

public interface BrandRepository {

    Brand save(Brand brand);

    Optional<Brand> findById(Long id);

    List<Brand> findAll(String tenantId, String keyword);

    Optional<Brand> findByCode(String tenantId, String brandCode);
}
