package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.Supplier;
import org.flowengine.asset.domain.model.query.SupplierQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.Optional;

public interface SupplierRepository {

    Supplier save(Supplier supplier);

    Optional<Supplier> findById(Long id);

    PageResult<Supplier> selectPage(String tenantId, int pageNum, int pageSize, SupplierQuery query);

    void logicalDeleteById(Long id);
}
