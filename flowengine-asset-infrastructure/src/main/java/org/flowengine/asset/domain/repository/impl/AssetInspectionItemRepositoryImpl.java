package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetInspectionItem;
import org.flowengine.asset.domain.model.query.InspectionItemQuery;
import org.flowengine.asset.domain.model.repository.AssetInspectionItemRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetInspectionItemMapper;
import org.flowengine.infrastructure.asset.persistence.AssetInspectionItemPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetInspectionItemRepositoryImpl implements AssetInspectionItemRepository {

    private final AssetInspectionItemMapper mapper;

    @Override
    public AssetInspectionItem save(AssetInspectionItem entity) {
        AssetInspectionItemPO po = PoBridge.toPo(entity, AssetInspectionItemPO.class);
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
    public Optional<AssetInspectionItem> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetInspectionItemPO>()
                .eq(AssetInspectionItemPO::getTenantId, tenantId)
                .eq(AssetInspectionItemPO::getDelFlag, "0")
                .eq(AssetInspectionItemPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetInspectionItem.class));
    }

    @Override
    public List<AssetInspectionItem> findByPlanId(String tenantId, Long planId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetInspectionItemPO>()
                .eq(AssetInspectionItemPO::getTenantId, tenantId)
                .eq(AssetInspectionItemPO::getDelFlag, "0")
                .eq(AssetInspectionItemPO::getPlanId, planId)
                ), AssetInspectionItem.class);
    }

    @Override
    public PageResult<AssetInspectionItem> selectPage(String tenantId, int pageNum, int pageSize, InspectionItemQuery query) {
        LambdaQueryWrapper<AssetInspectionItemPO> w = new LambdaQueryWrapper<AssetInspectionItemPO>()
                .eq(AssetInspectionItemPO::getTenantId, tenantId)
                .eq(AssetInspectionItemPO::getDelFlag, "0");
        if (query.planId() != null) w.eq(AssetInspectionItemPO::getPlanId, query.planId());
        w.orderByDesc(AssetInspectionItemPO::getCreateTime);
        IPage<AssetInspectionItemPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetInspectionItem.class),
                page.getTotal(), pageNum, pageSize);
    }
}
