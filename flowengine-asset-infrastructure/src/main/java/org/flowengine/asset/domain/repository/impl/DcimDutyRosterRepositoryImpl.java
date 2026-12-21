package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimDutyRoster;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimDutyRosterRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimDutyRosterMapper;
import org.flowengine.infrastructure.asset.persistence.DcimDutyRosterPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimDutyRosterRepositoryImpl implements DcimDutyRosterRepository {

    private final DcimDutyRosterMapper mapper;

    @Override
    public DcimDutyRoster save(DcimDutyRoster entity) {
        DcimDutyRosterPO po = PoBridge.toPo(entity, DcimDutyRosterPO.class);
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
    public java.util.Optional<DcimDutyRoster> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimDutyRosterPO>()
                .eq(DcimDutyRosterPO::getTenantId, tenantId)
                .eq(DcimDutyRosterPO::getDelFlag, "0")
                .eq(DcimDutyRosterPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimDutyRoster.class));
    }

    @Override
    public java.util.List<DcimDutyRoster> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<DcimDutyRosterPO>()
                .eq(DcimDutyRosterPO::getTenantId, tenantId)
                .eq(DcimDutyRosterPO::getDelFlag, "0")
                .orderByDesc(DcimDutyRosterPO::getCreateTime)), DcimDutyRoster.class);
    }

    @Override
    public PageResult<DcimDutyRoster> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimDutyRosterPO> w = new LambdaQueryWrapper<DcimDutyRosterPO>()
                .eq(DcimDutyRosterPO::getTenantId, tenantId)
                .eq(DcimDutyRosterPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimDutyRosterPO::getOperator, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(DcimDutyRosterPO::getShift, query.status());
        w.orderByDesc(DcimDutyRosterPO::getCreateTime);
        IPage<DcimDutyRosterPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimDutyRoster.class),
                page.getTotal(), pageNum, pageSize);
    }
}
