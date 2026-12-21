package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimReport;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimReportRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimReportMapper;
import org.flowengine.infrastructure.asset.persistence.DcimReportPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimReportRepositoryImpl implements DcimReportRepository {

    private final DcimReportMapper mapper;

    @Override
    public DcimReport save(DcimReport entity) {
        DcimReportPO po = PoBridge.toPo(entity, DcimReportPO.class);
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
    public java.util.Optional<DcimReport> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimReportPO>()
                .eq(DcimReportPO::getTenantId, tenantId)
                .eq(DcimReportPO::getDelFlag, "0")
                .eq(DcimReportPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimReport.class));
    }

    @Override
    public java.util.List<DcimReport> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<DcimReportPO>()
                .eq(DcimReportPO::getTenantId, tenantId)
                .eq(DcimReportPO::getDelFlag, "0")
                .orderByDesc(DcimReportPO::getCreateTime)), DcimReport.class);
    }

    @Override
    public PageResult<DcimReport> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimReportPO> w = new LambdaQueryWrapper<DcimReportPO>()
                .eq(DcimReportPO::getTenantId, tenantId)
                .eq(DcimReportPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimReportPO::getName, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(DcimReportPO::getReportType, query.status());
        w.orderByDesc(DcimReportPO::getCreateTime);
        IPage<DcimReportPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimReport.class),
                page.getTotal(), pageNum, pageSize);
    }
}
