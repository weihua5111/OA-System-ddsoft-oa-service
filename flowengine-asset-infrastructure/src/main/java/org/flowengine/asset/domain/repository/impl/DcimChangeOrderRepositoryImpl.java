package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimChangeOrder;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimChangeOrderRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimChangeOrderMapper;
import org.flowengine.infrastructure.asset.persistence.DcimChangeOrderPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimChangeOrderRepositoryImpl implements DcimChangeOrderRepository {

    private final DcimChangeOrderMapper mapper;

    @Override
    public DcimChangeOrder save(DcimChangeOrder entity) {
        DcimChangeOrderPO po = PoBridge.toPo(entity, DcimChangeOrderPO.class);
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
    public java.util.Optional<DcimChangeOrder> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimChangeOrderPO>()
                .eq(DcimChangeOrderPO::getTenantId, tenantId)
                .eq(DcimChangeOrderPO::getDelFlag, "0")
                .eq(DcimChangeOrderPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimChangeOrder.class));
    }

    @Override
    public java.util.List<DcimChangeOrder> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<DcimChangeOrderPO>()
                .eq(DcimChangeOrderPO::getTenantId, tenantId)
                .eq(DcimChangeOrderPO::getDelFlag, "0")
                .orderByDesc(DcimChangeOrderPO::getCreateTime)), DcimChangeOrder.class);
    }

    @Override
    public PageResult<DcimChangeOrder> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimChangeOrderPO> w = new LambdaQueryWrapper<DcimChangeOrderPO>()
                .eq(DcimChangeOrderPO::getTenantId, tenantId)
                .eq(DcimChangeOrderPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimChangeOrderPO::getChangeNo, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(DcimChangeOrderPO::getStatus, query.status());
        if (query.refId() != null && !query.refId().isBlank()) w.eq(DcimChangeOrderPO::getDeviceId, Long.valueOf(query.refId()));
        w.orderByDesc(DcimChangeOrderPO::getCreateTime);
        IPage<DcimChangeOrderPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimChangeOrder.class),
                page.getTotal(), pageNum, pageSize);
    }
}
