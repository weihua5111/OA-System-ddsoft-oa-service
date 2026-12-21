package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimDualControl;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimDualControlRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimDualControlMapper;
import org.flowengine.infrastructure.asset.persistence.DcimDualControlPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimDualControlRepositoryImpl implements DcimDualControlRepository {

    private final DcimDualControlMapper mapper;

    @Override
    public DcimDualControl save(DcimDualControl entity) {
        DcimDualControlPO po = PoBridge.toPo(entity, DcimDualControlPO.class);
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
    public java.util.Optional<DcimDualControl> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimDualControlPO>()
                .eq(DcimDualControlPO::getTenantId, tenantId)
                .eq(DcimDualControlPO::getDelFlag, "0")
                .eq(DcimDualControlPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimDualControl.class));
    }

    @Override
    public java.util.List<DcimDualControl> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<DcimDualControlPO>()
                .eq(DcimDualControlPO::getTenantId, tenantId)
                .eq(DcimDualControlPO::getDelFlag, "0")
                .orderByDesc(DcimDualControlPO::getCreateTime)), DcimDualControl.class);
    }

    @Override
    public PageResult<DcimDualControl> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimDualControlPO> w = new LambdaQueryWrapper<DcimDualControlPO>()
                .eq(DcimDualControlPO::getTenantId, tenantId)
                .eq(DcimDualControlPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimDualControlPO::getOperation, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(DcimDualControlPO::getStatus, query.status());
        w.orderByDesc(DcimDualControlPO::getCreateTime);
        IPage<DcimDualControlPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimDualControl.class),
                page.getTotal(), pageNum, pageSize);
    }
}
