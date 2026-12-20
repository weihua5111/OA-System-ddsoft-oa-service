package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetInspectionTask;
import org.flowengine.asset.domain.model.query.InspectionTaskQuery;
import org.flowengine.asset.domain.model.repository.AssetInspectionTaskRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetInspectionTaskMapper;
import org.flowengine.infrastructure.asset.persistence.AssetInspectionTaskPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetInspectionTaskRepositoryImpl implements AssetInspectionTaskRepository {

    private final AssetInspectionTaskMapper mapper;

    @Override
    public AssetInspectionTask save(AssetInspectionTask entity) {
        AssetInspectionTaskPO po = PoBridge.toPo(entity, AssetInspectionTaskPO.class);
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
    public Optional<AssetInspectionTask> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetInspectionTaskPO>()
                .eq(AssetInspectionTaskPO::getTenantId, tenantId)
                .eq(AssetInspectionTaskPO::getDelFlag, "0")
                .eq(AssetInspectionTaskPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetInspectionTask.class));
    }

    @Override
    public Optional<AssetInspectionTask> findByTaskNo(String tenantId, String taskNo) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetInspectionTaskPO>()
                .eq(AssetInspectionTaskPO::getTenantId, tenantId)
                .eq(AssetInspectionTaskPO::getDelFlag, "0")
                .eq(AssetInspectionTaskPO::getTaskNo, taskNo)
                )).map(po -> PoBridge.toDomain(po, AssetInspectionTask.class));
    }
    @Override
    public List<AssetInspectionTask> findByPlanId(String tenantId, Long planId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetInspectionTaskPO>()
                .eq(AssetInspectionTaskPO::getTenantId, tenantId)
                .eq(AssetInspectionTaskPO::getDelFlag, "0")
                .eq(AssetInspectionTaskPO::getPlanId, planId)
                ), AssetInspectionTask.class);
    }
    @Override
    public List<AssetInspectionTask> findByAssigneeIdAndStatus(String tenantId, Long assigneeId, String status) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetInspectionTaskPO>()
                .eq(AssetInspectionTaskPO::getTenantId, tenantId)
                .eq(AssetInspectionTaskPO::getDelFlag, "0")
                .eq(AssetInspectionTaskPO::getAssigneeId, assigneeId)
                .eq(AssetInspectionTaskPO::getStatus, status)
                ), AssetInspectionTask.class);
    }

    @Override
    public PageResult<AssetInspectionTask> selectPage(String tenantId, int pageNum, int pageSize, InspectionTaskQuery query) {
        LambdaQueryWrapper<AssetInspectionTaskPO> w = new LambdaQueryWrapper<AssetInspectionTaskPO>()
                .eq(AssetInspectionTaskPO::getTenantId, tenantId)
                .eq(AssetInspectionTaskPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetInspectionTaskPO::getTaskNo, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetInspectionTaskPO::getStatus, query.status());
        if (query.assigneeId() != null) w.eq(AssetInspectionTaskPO::getAssigneeId, query.assigneeId());
        if (query.planId() != null) w.eq(AssetInspectionTaskPO::getPlanId, query.planId());
        w.orderByDesc(AssetInspectionTaskPO::getCreateTime);
        IPage<AssetInspectionTaskPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetInspectionTask.class),
                page.getTotal(), pageNum, pageSize);
    }
}
