package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimOobTask;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimOobTaskRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimOobTaskMapper;
import org.flowengine.infrastructure.asset.persistence.DcimOobTaskPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimOobTaskRepositoryImpl implements DcimOobTaskRepository {

    private final DcimOobTaskMapper mapper;

    @Override
    public DcimOobTask save(DcimOobTask entity) {
        DcimOobTaskPO po = PoBridge.toPo(entity, DcimOobTaskPO.class);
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
    public java.util.Optional<DcimOobTask> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimOobTaskPO>()
                .eq(DcimOobTaskPO::getTenantId, tenantId)
                .eq(DcimOobTaskPO::getDelFlag, "0")
                .eq(DcimOobTaskPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimOobTask.class));
    }

    @Override
    public java.util.List<DcimOobTask> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<DcimOobTaskPO>()
                .eq(DcimOobTaskPO::getTenantId, tenantId)
                .eq(DcimOobTaskPO::getDelFlag, "0")
                .orderByDesc(DcimOobTaskPO::getCreateTime)), DcimOobTask.class);
    }

    @Override
    public PageResult<DcimOobTask> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimOobTaskPO> w = new LambdaQueryWrapper<DcimOobTaskPO>()
                .eq(DcimOobTaskPO::getTenantId, tenantId)
                .eq(DcimOobTaskPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimOobTaskPO::getTaskNo, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(DcimOobTaskPO::getStatus, query.status());
        if (query.refId() != null && !query.refId().isBlank()) w.eq(DcimOobTaskPO::getDeviceId, Long.valueOf(query.refId()));
        w.orderByDesc(DcimOobTaskPO::getCreateTime);
        IPage<DcimOobTaskPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimOobTask.class),
                page.getTotal(), pageNum, pageSize);
    }
}
