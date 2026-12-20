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
import org.flowengine.infrastructure.asset.mapper.AssetBomMapper;
import org.flowengine.infrastructure.asset.persistence.AssetBomPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetBomRepositoryImpl implements AssetBomRepository {

    private final AssetBomMapper mapper;
    private final AssetBomItemRepository itemRepository;

    @Override
    public AssetBom save(AssetBom entity) {
        AssetBomPO po = PoBridge.toPo(entity, AssetBomPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            // 显式乐观锁：revision 写在 WHERE 中，返回 0 说明被他人改过，不能静默覆盖
            int expected = entity.getRevision() == null ? 0 : entity.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] BOM已被他人修改，请刷新后重试");
            }
            entity.setRevision(expected + 1);
        }
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public Optional<AssetBom> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetBomPO>()
                .eq(AssetBomPO::getTenantId, tenantId)
                .eq(AssetBomPO::getDelFlag, "0")
                .eq(AssetBomPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetBom.class));
    }
    @Override
    public List<AssetBom> findByAssetId(String tenantId, Long assetId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetBomPO>()
                .eq(AssetBomPO::getTenantId, tenantId)
                .eq(AssetBomPO::getDelFlag, "0")
                .eq(AssetBomPO::getAssetId, assetId)
                .orderByDesc(AssetBomPO::getRevisionNo)), AssetBom.class);
    }

    @Override
    public Optional<AssetBom> findLatest(String tenantId, Long assetId) {
        return findByAssetId(tenantId, assetId).stream().findFirst();
    }

    @Override
    public void logicalDeleteItems(String tenantId, Long bomId) {
        itemRepository.logicalDeleteByBomId(tenantId, bomId);
    }

    @Override
    public void logicalDeleteById(String tenantId, Long bomId) {
        mapper.update(new AssetBomPO(), new LambdaUpdateWrapper<AssetBomPO>()
                .eq(AssetBomPO::getTenantId, tenantId)
                .eq(AssetBomPO::getId, bomId)
                .eq(AssetBomPO::getDelFlag, "0")
                .set(AssetBomPO::getDelFlag, "1"));
    }

    @Override
    public List<AssetBomItem> findItems(String tenantId, Long bomId) {
        return itemRepository.findByBomId(tenantId, bomId);
    }

    @Override
    public AssetBomItem saveItem(AssetBomItem item) {
        return itemRepository.save(item);
    }
}
