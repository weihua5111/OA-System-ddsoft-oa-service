package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimAlertEvent;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimAlertEventRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimAlertEventMapper;
import org.flowengine.infrastructure.asset.persistence.DcimAlertEventPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimAlertEventRepositoryImpl implements DcimAlertEventRepository {

    private final DcimAlertEventMapper mapper;

    @Override
    public DcimAlertEvent save(DcimAlertEvent entity) {
        DcimAlertEventPO po = PoBridge.toPo(entity, DcimAlertEventPO.class);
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
    public java.util.Optional<DcimAlertEvent> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimAlertEventPO>()
                .eq(DcimAlertEventPO::getTenantId, tenantId)
                .eq(DcimAlertEventPO::getDelFlag, "0")
                .eq(DcimAlertEventPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimAlertEvent.class));
    }

    @Override
    public java.util.List<DcimAlertEvent> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<DcimAlertEventPO>()
                .eq(DcimAlertEventPO::getTenantId, tenantId)
                .eq(DcimAlertEventPO::getDelFlag, "0")
                .orderByDesc(DcimAlertEventPO::getCreateTime)), DcimAlertEvent.class);
    }

    @Override
    public PageResult<DcimAlertEvent> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimAlertEventPO> w = new LambdaQueryWrapper<DcimAlertEventPO>()
                .eq(DcimAlertEventPO::getTenantId, tenantId)
                .eq(DcimAlertEventPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimAlertEventPO::getAlertNo, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(DcimAlertEventPO::getStatus, query.status());
        if (query.refId() != null && !query.refId().isBlank()) w.eq(DcimAlertEventPO::getPointId, Long.valueOf(query.refId()));
        w.orderByDesc(DcimAlertEventPO::getCreateTime);
        IPage<DcimAlertEventPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimAlertEvent.class),
                page.getTotal(), pageNum, pageSize);
    }
}
