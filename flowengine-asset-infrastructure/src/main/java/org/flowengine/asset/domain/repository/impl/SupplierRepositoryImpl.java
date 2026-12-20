package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.Supplier;
import org.flowengine.asset.domain.model.query.SupplierQuery;
import org.flowengine.asset.domain.model.repository.SupplierRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.SupplierMapper;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.infrastructure.asset.persistence.SupplierPO;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class SupplierRepositoryImpl implements SupplierRepository {

    private final SupplierMapper mapper;

    @Override
    public Supplier save(Supplier supplier) {
        SupplierPO po = PoBridge.toPo(supplier, SupplierPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            int expected = supplier.getRevision() == null ? 0 : supplier.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 供应商已被他人修改，请刷新后重试");
            }
        }
        supplier.setId(po.getId());
        return supplier;
    }

    @Override
    public Optional<Supplier> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id))
                .map(po -> PoBridge.toDomain(po, Supplier.class));
    }

    @Override
    public PageResult<Supplier> selectPage(String tenantId, int pageNum, int pageSize, SupplierQuery query) {
        LambdaQueryWrapper<SupplierPO> w = new LambdaQueryWrapper<SupplierPO>()
                .eq(SupplierPO::getTenantId, tenantId)
                .eq(SupplierPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) {
            w.like(SupplierPO::getSupplierName, query.keyword());
        }
        if (query.status() != null && !query.status().isBlank()) {
            w.eq(SupplierPO::getStatus, query.status());
        }
        if (query.supplierType() != null && !query.supplierType().isBlank()) {
            w.eq(SupplierPO::getSupplierType, query.supplierType());
        }
        w.orderByAsc(SupplierPO::getSupplierCode);
        IPage<SupplierPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), Supplier.class),
                page.getTotal(), pageNum, pageSize);
    }

    @Override
    public void logicalDeleteById(Long id) {
        mapper.update(new SupplierPO(), new LambdaUpdateWrapper<SupplierPO>()
                .eq(SupplierPO::getId, id)
                .set(SupplierPO::getDelFlag, "1"));
    }
}
