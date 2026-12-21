package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimMonitorPoint;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimMonitorPointRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimMonitorPointMapper;
import org.flowengine.infrastructure.asset.persistence.DcimMonitorPointPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimMonitorPointRepositoryImpl implements DcimMonitorPointRepository {

    private final DcimMonitorPointMapper mapper;

    @Override
    public DcimMonitorPoint save(DcimMonitorPoint entity) {
        DcimMonitorPointPO po = PoBridge.toPo(entity, DcimMonitorPointPO.class);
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
    public java.util.Optional<DcimMonitorPoint> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimMonitorPointPO>()
                .eq(DcimMonitorPointPO::getTenantId, tenantId)
                .eq(DcimMonitorPointPO::getDelFlag, "0")
                .eq(DcimMonitorPointPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimMonitorPoint.class));
    }

    @Override
    public java.util.List<DcimMonitorPoint> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<DcimMonitorPointPO>()
                .eq(DcimMonitorPointPO::getTenantId, tenantId)
                .eq(DcimMonitorPointPO::getDelFlag, "0")
                .orderByDesc(DcimMonitorPointPO::getCreateTime)), DcimMonitorPoint.class);
    }

    @Override
    public PageResult<DcimMonitorPoint> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimMonitorPointPO> w = new LambdaQueryWrapper<DcimMonitorPointPO>()
                .eq(DcimMonitorPointPO::getTenantId, tenantId)
                .eq(DcimMonitorPointPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimMonitorPointPO::getPointName, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(DcimMonitorPointPO::getStatus, query.status());
        if (query.refId() != null && !query.refId().isBlank()) w.eq(DcimMonitorPointPO::getDeviceId, Long.valueOf(query.refId()));
        w.orderByDesc(DcimMonitorPointPO::getCreateTime);
        IPage<DcimMonitorPointPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimMonitorPoint.class),
                page.getTotal(), pageNum, pageSize);
    }
}
