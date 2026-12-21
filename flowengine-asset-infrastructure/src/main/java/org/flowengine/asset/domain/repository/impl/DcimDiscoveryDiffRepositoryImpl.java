package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimDiscoveryDiff;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimDiscoveryDiffRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimDiscoveryDiffMapper;
import org.flowengine.infrastructure.asset.persistence.DcimDiscoveryDiffPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimDiscoveryDiffRepositoryImpl implements DcimDiscoveryDiffRepository {

    private final DcimDiscoveryDiffMapper mapper;

    @Override
    public DcimDiscoveryDiff save(DcimDiscoveryDiff entity) {
        DcimDiscoveryDiffPO po = PoBridge.toPo(entity, DcimDiscoveryDiffPO.class);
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
    public java.util.Optional<DcimDiscoveryDiff> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimDiscoveryDiffPO>()
                .eq(DcimDiscoveryDiffPO::getTenantId, tenantId)
                .eq(DcimDiscoveryDiffPO::getDelFlag, "0")
                .eq(DcimDiscoveryDiffPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimDiscoveryDiff.class));
    }

    @Override
    public java.util.List<DcimDiscoveryDiff> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<DcimDiscoveryDiffPO>()
                .eq(DcimDiscoveryDiffPO::getTenantId, tenantId)
                .eq(DcimDiscoveryDiffPO::getDelFlag, "0")
                .orderByDesc(DcimDiscoveryDiffPO::getCreateTime)), DcimDiscoveryDiff.class);
    }

    @Override
    public PageResult<DcimDiscoveryDiff> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimDiscoveryDiffPO> w = new LambdaQueryWrapper<DcimDiscoveryDiffPO>()
                .eq(DcimDiscoveryDiffPO::getTenantId, tenantId)
                .eq(DcimDiscoveryDiffPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimDiscoveryDiffPO::getDetail, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(DcimDiscoveryDiffPO::getDiffType, query.status());
        if (query.refId() != null && !query.refId().isBlank()) w.eq(DcimDiscoveryDiffPO::getTaskId, Long.valueOf(query.refId()));
        w.orderByDesc(DcimDiscoveryDiffPO::getCreateTime);
        IPage<DcimDiscoveryDiffPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimDiscoveryDiff.class),
                page.getTotal(), pageNum, pageSize);
    }
}
