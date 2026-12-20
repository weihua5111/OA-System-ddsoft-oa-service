package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetInventoryTask;
import org.flowengine.asset.domain.model.query.InventoryTaskQuery;
import org.flowengine.asset.domain.model.repository.AssetInventoryTaskRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetInventoryTaskMapper;
import org.flowengine.infrastructure.asset.persistence.AssetInventoryTaskPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetInventoryTaskRepositoryImpl implements AssetInventoryTaskRepository {

    private final AssetInventoryTaskMapper mapper;

    @Override
    public AssetInventoryTask save(AssetInventoryTask entity) {
        AssetInventoryTaskPO po = PoBridge.toPo(entity, AssetInventoryTaskPO.class);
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
    public Optional<AssetInventoryTask> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetInventoryTaskPO>()
                .eq(AssetInventoryTaskPO::getTenantId, tenantId)
                .eq(AssetInventoryTaskPO::getDelFlag, "0")
                .eq(AssetInventoryTaskPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetInventoryTask.class));
    }

    @Override
    public Optional<AssetInventoryTask> findByTaskNo(String tenantId, String taskNo) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetInventoryTaskPO>()
                .eq(AssetInventoryTaskPO::getTenantId, tenantId)
                .eq(AssetInventoryTaskPO::getDelFlag, "0")
                .eq(AssetInventoryTaskPO::getTaskNo, taskNo)
                )).map(po -> PoBridge.toDomain(po, AssetInventoryTask.class));
    }
    @Override
    public List<AssetInventoryTask> findByPlanNo(String tenantId, String planNo) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetInventoryTaskPO>()
                .eq(AssetInventoryTaskPO::getTenantId, tenantId)
                .eq(AssetInventoryTaskPO::getDelFlag, "0")
                .eq(AssetInventoryTaskPO::getPlanNo, planNo)
                ), AssetInventoryTask.class);
    }

    @Override
    public PageResult<AssetInventoryTask> selectPage(String tenantId, int pageNum, int pageSize, InventoryTaskQuery query) {
        LambdaQueryWrapper<AssetInventoryTaskPO> w = new LambdaQueryWrapper<AssetInventoryTaskPO>()
                .eq(AssetInventoryTaskPO::getTenantId, tenantId)
                .eq(AssetInventoryTaskPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetInventoryTaskPO::getTaskNo, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetInventoryTaskPO::getStatus, query.status());
        if (query.ownerId() != null) w.eq(AssetInventoryTaskPO::getOwnerId, query.ownerId());
        if (query.planNo() != null && !query.planNo().isBlank()) w.eq(AssetInventoryTaskPO::getPlanNo, query.planNo());
        w.orderByDesc(AssetInventoryTaskPO::getCreateTime);
        IPage<AssetInventoryTaskPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetInventoryTask.class),
                page.getTotal(), pageNum, pageSize);
    }
}
