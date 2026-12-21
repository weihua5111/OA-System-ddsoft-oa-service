package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimDiscoveryTask;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimDiscoveryTaskRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimDiscoveryTaskMapper;
import org.flowengine.infrastructure.asset.persistence.DcimDiscoveryTaskPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimDiscoveryTaskRepositoryImpl implements DcimDiscoveryTaskRepository {

    private final DcimDiscoveryTaskMapper mapper;

    @Override
    public DcimDiscoveryTask save(DcimDiscoveryTask entity) {
        DcimDiscoveryTaskPO po = PoBridge.toPo(entity, DcimDiscoveryTaskPO.class);
        if (po.getId() == null) {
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
    public java.util.Optional<DcimDiscoveryTask> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimDiscoveryTaskPO>()
                .eq(DcimDiscoveryTaskPO::getTenantId, tenantId)
                .eq(DcimDiscoveryTaskPO::getDelFlag, "0")
                .eq(DcimDiscoveryTaskPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimDiscoveryTask.class));
    }

    @Override
    public java.util.List<DcimDiscoveryTask> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<DcimDiscoveryTaskPO>()
                .eq(DcimDiscoveryTaskPO::getTenantId, tenantId)
                .eq(DcimDiscoveryTaskPO::getDelFlag, "0")
                .orderByDesc(DcimDiscoveryTaskPO::getCreateTime)), DcimDiscoveryTask.class);
    }

    @Override
    public PageResult<DcimDiscoveryTask> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimDiscoveryTaskPO> w = new LambdaQueryWrapper<DcimDiscoveryTaskPO>()
                .eq(DcimDiscoveryTaskPO::getTenantId, tenantId)
                .eq(DcimDiscoveryTaskPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimDiscoveryTaskPO::getTaskNo, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(DcimDiscoveryTaskPO::getStatus, query.status());
        w.orderByDesc(DcimDiscoveryTaskPO::getCreateTime);
        IPage<DcimDiscoveryTaskPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimDiscoveryTask.class),
                page.getTotal(), pageNum, pageSize);
    }
}
