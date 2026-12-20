package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetSelfServiceTask;
import org.flowengine.asset.domain.model.query.SelfServiceTaskQuery;
import org.flowengine.asset.domain.model.repository.AssetSelfServiceTaskRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetSelfServiceTaskMapper;
import org.flowengine.infrastructure.asset.persistence.AssetSelfServiceTaskPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetSelfServiceTaskRepositoryImpl implements AssetSelfServiceTaskRepository {

    private final AssetSelfServiceTaskMapper mapper;

    @Override
    public AssetSelfServiceTask save(AssetSelfServiceTask entity) {
        AssetSelfServiceTaskPO po = PoBridge.toPo(entity, AssetSelfServiceTaskPO.class);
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
    public Optional<AssetSelfServiceTask> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetSelfServiceTaskPO>()
                .eq(AssetSelfServiceTaskPO::getTenantId, tenantId)
                .eq(AssetSelfServiceTaskPO::getDelFlag, "0")
                .eq(AssetSelfServiceTaskPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetSelfServiceTask.class));
    }

    @Override
    public Optional<AssetSelfServiceTask> findByTaskNo(String tenantId, String taskNo) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetSelfServiceTaskPO>()
                .eq(AssetSelfServiceTaskPO::getTenantId, tenantId)
                .eq(AssetSelfServiceTaskPO::getDelFlag, "0")
                .eq(AssetSelfServiceTaskPO::getTaskNo, taskNo)
                )).map(po -> PoBridge.toDomain(po, AssetSelfServiceTask.class));
    }
    @Override
    public List<AssetSelfServiceTask> findByAssigneeIdAndStatus(String tenantId, Long assigneeId, String status) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetSelfServiceTaskPO>()
                .eq(AssetSelfServiceTaskPO::getTenantId, tenantId)
                .eq(AssetSelfServiceTaskPO::getDelFlag, "0")
                .eq(AssetSelfServiceTaskPO::getAssigneeId, assigneeId)
                .eq(AssetSelfServiceTaskPO::getStatus, status)
                ), AssetSelfServiceTask.class);
    }

    @Override
    public PageResult<AssetSelfServiceTask> selectPage(String tenantId, int pageNum, int pageSize, SelfServiceTaskQuery query) {
        LambdaQueryWrapper<AssetSelfServiceTaskPO> w = new LambdaQueryWrapper<AssetSelfServiceTaskPO>()
                .eq(AssetSelfServiceTaskPO::getTenantId, tenantId)
                .eq(AssetSelfServiceTaskPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetSelfServiceTaskPO::getTaskNo, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetSelfServiceTaskPO::getStatus, query.status());
        if (query.assigneeId() != null) w.eq(AssetSelfServiceTaskPO::getAssigneeId, query.assigneeId());
        w.orderByDesc(AssetSelfServiceTaskPO::getCreateTime);
        IPage<AssetSelfServiceTaskPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetSelfServiceTask.class),
                page.getTotal(), pageNum, pageSize);
    }
}
