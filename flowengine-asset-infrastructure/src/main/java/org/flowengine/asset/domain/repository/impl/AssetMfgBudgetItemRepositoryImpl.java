package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetMfgBudgetItem;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.asset.domain.model.repository.AssetMfgBudgetItemRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetMfgBudgetItemMapper;
import org.flowengine.infrastructure.asset.persistence.AssetMfgBudgetItemPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;


@Repository
@RequiredArgsConstructor
public class AssetMfgBudgetItemRepositoryImpl implements AssetMfgBudgetItemRepository {

    private final AssetMfgBudgetItemMapper mapper;

    @Override
    public AssetMfgBudgetItem save(AssetMfgBudgetItem entity) {
        AssetMfgBudgetItemPO po = PoBridge.toPo(entity, AssetMfgBudgetItemPO.class);
        if (po.getId() == null) {
            // 自定义雪花 ID 显式生成，避免依赖框架隐式填充造成的主键空值。
            po.setId(SnowflakeIdUtils.nextId());
            po.setDelFlag("0");
            if (po.getRevision() == null) po.setRevision(0);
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
    public Optional<AssetMfgBudgetItem> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetMfgBudgetItemPO>()
                .eq(AssetMfgBudgetItemPO::getTenantId, tenantId)
                .eq(AssetMfgBudgetItemPO::getDelFlag, "0")
                .eq(AssetMfgBudgetItemPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetMfgBudgetItem.class));
    }
    @Override
    public List<AssetMfgBudgetItem> findByBudgetId(String tenantId, Long budgetId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetMfgBudgetItemPO>()
                .eq(AssetMfgBudgetItemPO::getTenantId, tenantId)
                .eq(AssetMfgBudgetItemPO::getDelFlag, "0")
                .eq(AssetMfgBudgetItemPO::getBudgetId, budgetId)
                .orderByAsc(AssetMfgBudgetItemPO::getId)), AssetMfgBudgetItem.class);
    }

}
