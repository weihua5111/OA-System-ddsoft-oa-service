package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimDeviceExt;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimDeviceExtRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimDeviceExtMapper;
import org.flowengine.infrastructure.asset.persistence.DcimDeviceExtPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimDeviceExtRepositoryImpl implements DcimDeviceExtRepository {

    private final DcimDeviceExtMapper mapper;

    @Override
    public DcimDeviceExt save(DcimDeviceExt entity) {
        DcimDeviceExtPO po = PoBridge.toPo(entity, DcimDeviceExtPO.class);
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
    public java.util.Optional<DcimDeviceExt> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimDeviceExtPO>()
                .eq(DcimDeviceExtPO::getTenantId, tenantId)
                .eq(DcimDeviceExtPO::getDelFlag, "0")
                .eq(DcimDeviceExtPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimDeviceExt.class));
    }

    @Override
    public java.util.List<DcimDeviceExt> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<DcimDeviceExtPO>()
                .eq(DcimDeviceExtPO::getTenantId, tenantId)
                .eq(DcimDeviceExtPO::getDelFlag, "0")
                .orderByDesc(DcimDeviceExtPO::getCreateTime)), DcimDeviceExt.class);
    }

    @Override
    public PageResult<DcimDeviceExt> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimDeviceExtPO> w = new LambdaQueryWrapper<DcimDeviceExtPO>()
                .eq(DcimDeviceExtPO::getTenantId, tenantId)
                .eq(DcimDeviceExtPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimDeviceExtPO::getName, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(DcimDeviceExtPO::getStatus, query.status());
        if (query.refId() != null && !query.refId().isBlank()) w.eq(DcimDeviceExtPO::getAssetId, Long.valueOf(query.refId()));
        w.orderByDesc(DcimDeviceExtPO::getCreateTime);
        IPage<DcimDeviceExtPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimDeviceExt.class),
                page.getTotal(), pageNum, pageSize);
    }
}
