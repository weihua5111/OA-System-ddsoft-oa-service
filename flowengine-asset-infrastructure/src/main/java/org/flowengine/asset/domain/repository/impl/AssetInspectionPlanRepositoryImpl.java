package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetInspectionPlan;
import org.flowengine.asset.domain.model.query.InspectionPlanQuery;
import org.flowengine.asset.domain.model.repository.AssetInspectionPlanRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetInspectionPlanMapper;
import org.flowengine.infrastructure.asset.persistence.AssetInspectionPlanPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetInspectionPlanRepositoryImpl implements AssetInspectionPlanRepository {

    private final AssetInspectionPlanMapper mapper;

    @Override
    public AssetInspectionPlan save(AssetInspectionPlan entity) {
        AssetInspectionPlanPO po = PoBridge.toPo(entity, AssetInspectionPlanPO.class);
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
    public Optional<AssetInspectionPlan> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetInspectionPlanPO>()
                .eq(AssetInspectionPlanPO::getTenantId, tenantId)
                .eq(AssetInspectionPlanPO::getDelFlag, "0")
                .eq(AssetInspectionPlanPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetInspectionPlan.class));
    }

    @Override
    public Optional<AssetInspectionPlan> findByPlanNo(String tenantId, String planNo) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetInspectionPlanPO>()
                .eq(AssetInspectionPlanPO::getTenantId, tenantId)
                .eq(AssetInspectionPlanPO::getDelFlag, "0")
                .eq(AssetInspectionPlanPO::getPlanNo, planNo)
                )).map(po -> PoBridge.toDomain(po, AssetInspectionPlan.class));
    }
    @Override
    public List<AssetInspectionPlan> findByStatus(String tenantId, String status) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetInspectionPlanPO>()
                .eq(AssetInspectionPlanPO::getTenantId, tenantId)
                .eq(AssetInspectionPlanPO::getDelFlag, "0")
                .eq(AssetInspectionPlanPO::getStatus, status)
                ), AssetInspectionPlan.class);
    }

    @Override
    public PageResult<AssetInspectionPlan> selectPage(String tenantId, int pageNum, int pageSize, InspectionPlanQuery query) {
        LambdaQueryWrapper<AssetInspectionPlanPO> w = new LambdaQueryWrapper<AssetInspectionPlanPO>()
                .eq(AssetInspectionPlanPO::getTenantId, tenantId)
                .eq(AssetInspectionPlanPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetInspectionPlanPO::getPlanNo, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetInspectionPlanPO::getStatus, query.status());
        w.orderByDesc(AssetInspectionPlanPO::getCreateTime);
        IPage<AssetInspectionPlanPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetInspectionPlan.class),
                page.getTotal(), pageNum, pageSize);
    }
}
