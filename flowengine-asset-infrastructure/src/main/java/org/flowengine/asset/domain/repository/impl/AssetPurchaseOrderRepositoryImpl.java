package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetPurchaseOrder;
import org.flowengine.asset.domain.model.query.PurchaseOrderQuery;
import org.flowengine.asset.domain.model.repository.AssetPurchaseOrderRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetPurchaseOrderMapper;
import org.flowengine.infrastructure.asset.persistence.AssetPurchaseOrderPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetPurchaseOrderRepositoryImpl implements AssetPurchaseOrderRepository {

    private final AssetPurchaseOrderMapper mapper;

    @Override
    public AssetPurchaseOrder save(AssetPurchaseOrder entity) {
        AssetPurchaseOrderPO po = PoBridge.toPo(entity, AssetPurchaseOrderPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            int expected = entity.getRevision() == null ? 0 : entity.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 记录已被他人修改，请刷新后重试");
            }
            entity.setRevision(expected + 1);
        }
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public Optional<AssetPurchaseOrder> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetPurchaseOrderPO>()
                .eq(AssetPurchaseOrderPO::getTenantId, tenantId)
                .eq(AssetPurchaseOrderPO::getDelFlag, "0")
                .eq(AssetPurchaseOrderPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetPurchaseOrder.class));
    }

    @Override
    public Optional<AssetPurchaseOrder> findByOrderNo(String tenantId, String orderNo) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetPurchaseOrderPO>()
                .eq(AssetPurchaseOrderPO::getTenantId, tenantId)
                .eq(AssetPurchaseOrderPO::getDelFlag, "0")
                .eq(AssetPurchaseOrderPO::getOrderNo, orderNo)
                )).map(po -> PoBridge.toDomain(po, AssetPurchaseOrder.class));
    }

    @Override
    public PageResult<AssetPurchaseOrder> selectPage(String tenantId, int pageNum, int pageSize, PurchaseOrderQuery query) {
        LambdaQueryWrapper<AssetPurchaseOrderPO> w = new LambdaQueryWrapper<AssetPurchaseOrderPO>()
                .eq(AssetPurchaseOrderPO::getTenantId, tenantId)
                .eq(AssetPurchaseOrderPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetPurchaseOrderPO::getOrderNo, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetPurchaseOrderPO::getStatus, query.status());
        if (query.supplierId() != null) w.eq(AssetPurchaseOrderPO::getSupplierId, query.supplierId());
        w.orderByDesc(AssetPurchaseOrderPO::getCreateTime);
        IPage<AssetPurchaseOrderPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetPurchaseOrder.class),
                page.getTotal(), pageNum, pageSize);
    }
}
