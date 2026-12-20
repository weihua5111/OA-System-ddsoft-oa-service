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
import org.flowengine.infrastructure.asset.mapper.AssetSparePartMapper;
import org.flowengine.infrastructure.asset.persistence.AssetSparePartPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetSparePartRepositoryImpl implements AssetSparePartRepository {

    private final AssetSparePartMapper mapper;

    @Override
    public AssetSparePart save(AssetSparePart entity) {
        AssetSparePartPO po = PoBridge.toPo(entity, AssetSparePartPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            // 显式乐观锁：revision 写在 WHERE 中，返回 0 说明被他人改过，不能静默覆盖
            int expected = entity.getRevision() == null ? 0 : entity.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 备件已被他人修改，请刷新后重试");
            }
            entity.setRevision(expected + 1);
        }
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public Optional<AssetSparePart> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetSparePartPO>()
                .eq(AssetSparePartPO::getTenantId, tenantId)
                .eq(AssetSparePartPO::getDelFlag, "0")
                .eq(AssetSparePartPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetSparePart.class));
    }
    @Override
    public Optional<AssetSparePart> findByPartCode(String tenantId, String partCode) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetSparePartPO>()
                .eq(AssetSparePartPO::getTenantId, tenantId)
                .eq(AssetSparePartPO::getDelFlag, "0")
                .eq(AssetSparePartPO::getPartCode, partCode)))
                .map(po -> PoBridge.toDomain(po, AssetSparePart.class));
    }

    @Override
    public PageResult<AssetSparePart> selectPage(String tenantId, int pageNum, int pageSize, SparePartQuery query) {
        LambdaQueryWrapper<AssetSparePartPO> w = new LambdaQueryWrapper<AssetSparePartPO>()
                .eq(AssetSparePartPO::getTenantId, tenantId)
                .eq(AssetSparePartPO::getDelFlag, "0");
        if (query.category() != null && !query.category().isBlank()) {
            w.eq(AssetSparePartPO::getCategory, query.category());
        }
        if (query.abc() != null && !query.abc().isBlank()) {
            w.eq(AssetSparePartPO::getAbc, query.abc());
        }
        if (query.keyword() != null && !query.keyword().isBlank()) {
            w.and(inner -> inner.like(AssetSparePartPO::getPartCode, query.keyword())
                    .or().like(AssetSparePartPO::getPartName, query.keyword()));
        }
        w.orderByAsc(AssetSparePartPO::getPartCode);
        IPage<AssetSparePartPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetSparePart.class),
                page.getTotal(), pageNum, pageSize);
    }

}
