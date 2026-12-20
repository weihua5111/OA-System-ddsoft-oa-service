package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.*;
import org.flowengine.asset.domain.model.query.*;
import org.flowengine.asset.domain.model.repository.*;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetStockInMapper;
import org.flowengine.infrastructure.asset.persistence.AssetStockInPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetStockInRepositoryImpl implements AssetStockInRepository {

    private final AssetStockInMapper mapper;
    private final AssetStockInItemRepository itemRepository;

    @Override
    public AssetStockIn save(AssetStockIn entity) {
        AssetStockInPO po = PoBridge.toPo(entity, AssetStockInPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            // 显式乐观锁：revision 写在 WHERE 中，返回 0 说明被他人改过，不能静默覆盖
            int expected = entity.getRevision() == null ? 0 : entity.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 入库单已被他人修改，请刷新后重试");
            }
            entity.setRevision(expected + 1);
        }
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public Optional<AssetStockIn> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetStockInPO>()
                .eq(AssetStockInPO::getTenantId, tenantId)
                .eq(AssetStockInPO::getDelFlag, "0")
                .eq(AssetStockInPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetStockIn.class));
    }
    @Override
    public Optional<AssetStockIn> findByStockInNo(String tenantId, String stockInNo) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetStockInPO>()
                .eq(AssetStockInPO::getTenantId, tenantId)
                .eq(AssetStockInPO::getDelFlag, "0")
                .eq(AssetStockInPO::getStockInNo, stockInNo)))
                .map(po -> PoBridge.toDomain(po, AssetStockIn.class));
    }

    @Override
    public PageResult<AssetStockIn> selectPage(String tenantId, int pageNum, int pageSize, StockInQuery query) {
        LambdaQueryWrapper<AssetStockInPO> w = new LambdaQueryWrapper<AssetStockInPO>()
                .eq(AssetStockInPO::getTenantId, tenantId)
                .eq(AssetStockInPO::getDelFlag, "0");
        if (query.status() != null && !query.status().isBlank()) {
            w.eq(AssetStockInPO::getStatus, query.status());
        }
        if (query.supplierId() != null) {
            w.eq(AssetStockInPO::getSupplierId, query.supplierId());
        }
        if (query.keyword() != null && !query.keyword().isBlank()) {
            w.and(inner -> inner.like(AssetStockInPO::getStockInNo, query.keyword())
                    .or().like(AssetStockInPO::getSupplierName, query.keyword()));
        }
        w.orderByDesc(AssetStockInPO::getPostTime);
        IPage<AssetStockInPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetStockIn.class),
                page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<AssetStockInItem> findItems(String tenantId, Long stockInId) {
        return itemRepository.findByStockInId(tenantId, stockInId);
    }

    @Override
    public AssetStockInItem saveItem(AssetStockInItem item) {
        return itemRepository.save(item);
    }
}
