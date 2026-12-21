package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimLifecycleEvent;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimLifecycleEventRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimLifecycleEventMapper;
import org.flowengine.infrastructure.asset.persistence.DcimLifecycleEventPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimLifecycleEventRepositoryImpl implements DcimLifecycleEventRepository {

    private final DcimLifecycleEventMapper mapper;

    @Override
    public DcimLifecycleEvent save(DcimLifecycleEvent entity) {
        DcimLifecycleEventPO po = PoBridge.toPo(entity, DcimLifecycleEventPO.class);
        po.setId(SnowflakeIdUtils.nextId());
        po.setDelFlag("0");
        mapper.insert(po);
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public java.util.Optional<DcimLifecycleEvent> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimLifecycleEventPO>()
                .eq(DcimLifecycleEventPO::getTenantId, tenantId)
                .eq(DcimLifecycleEventPO::getDelFlag, "0")
                .eq(DcimLifecycleEventPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimLifecycleEvent.class));
    }


    @Override
    public PageResult<DcimLifecycleEvent> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimLifecycleEventPO> w = new LambdaQueryWrapper<DcimLifecycleEventPO>()
                .eq(DcimLifecycleEventPO::getTenantId, tenantId)
                .eq(DcimLifecycleEventPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimLifecycleEventPO::getReason, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(DcimLifecycleEventPO::getToStatus, query.status());
        if (query.refId() != null && !query.refId().isBlank()) w.eq(DcimLifecycleEventPO::getDeviceId, Long.valueOf(query.refId()));
        w.orderByDesc(DcimLifecycleEventPO::getCreateTime);
        IPage<DcimLifecycleEventPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimLifecycleEvent.class),
                page.getTotal(), pageNum, pageSize);
    }
}
