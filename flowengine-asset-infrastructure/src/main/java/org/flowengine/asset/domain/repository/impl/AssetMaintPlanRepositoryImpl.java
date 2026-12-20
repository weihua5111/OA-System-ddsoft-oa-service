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
import org.flowengine.infrastructure.asset.mapper.AssetMaintPlanMapper;
import org.flowengine.infrastructure.asset.persistence.AssetMaintPlanPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetMaintPlanRepositoryImpl implements AssetMaintPlanRepository {

    private final AssetMaintPlanMapper mapper;

    @Override
    public AssetMaintPlan save(AssetMaintPlan entity) {
        AssetMaintPlanPO po = PoBridge.toPo(entity, AssetMaintPlanPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            // 显式乐观锁：revision 写在 WHERE 中，返回 0 说明被他人改过，不能静默覆盖
            int expected = entity.getRevision() == null ? 0 : entity.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 维保计划已被他人修改，请刷新后重试");
            }
            entity.setRevision(expected + 1);
        }
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public Optional<AssetMaintPlan> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetMaintPlanPO>()
                .eq(AssetMaintPlanPO::getTenantId, tenantId)
                .eq(AssetMaintPlanPO::getDelFlag, "0")
                .eq(AssetMaintPlanPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetMaintPlan.class));
    }
    @Override
    public Optional<AssetMaintPlan> findByPlanNo(String tenantId, String planNo) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetMaintPlanPO>()
                .eq(AssetMaintPlanPO::getTenantId, tenantId)
                .eq(AssetMaintPlanPO::getDelFlag, "0")
                .eq(AssetMaintPlanPO::getPlanNo, planNo)))
                .map(po -> PoBridge.toDomain(po, AssetMaintPlan.class));
    }

    @Override
    public PageResult<AssetMaintPlan> selectPage(String tenantId, int pageNum, int pageSize, MaintPlanQuery query) {
        LambdaQueryWrapper<AssetMaintPlanPO> w = new LambdaQueryWrapper<AssetMaintPlanPO>()
                .eq(AssetMaintPlanPO::getTenantId, tenantId)
                .eq(AssetMaintPlanPO::getDelFlag, "0");
        if (query.status() != null && !query.status().isBlank()) {
            w.eq(AssetMaintPlanPO::getStatus, query.status());
        }
        if (query.triggerType() != null && !query.triggerType().isBlank()) {
            w.eq(AssetMaintPlanPO::getTriggerType, query.triggerType());
        }
        if (query.keyword() != null && !query.keyword().isBlank()) {
            w.and(inner -> inner.like(AssetMaintPlanPO::getPlanNo, query.keyword())
                    .or().like(AssetMaintPlanPO::getName, query.keyword()));
        }
        w.orderByAsc(AssetMaintPlanPO::getNextDue);
        IPage<AssetMaintPlanPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetMaintPlan.class),
                page.getTotal(), pageNum, pageSize);
    }

}
