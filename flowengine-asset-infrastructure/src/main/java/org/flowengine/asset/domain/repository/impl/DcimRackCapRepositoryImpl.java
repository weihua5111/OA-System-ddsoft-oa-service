package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimRackCap;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimRackCapRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimRackCapMapper;
import org.flowengine.infrastructure.asset.persistence.DcimRackCapPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimRackCapRepositoryImpl implements DcimRackCapRepository {

    private final DcimRackCapMapper mapper;

    @Override
    public DcimRackCap save(DcimRackCap entity) {
        DcimRackCapPO po = PoBridge.toPo(entity, DcimRackCapPO.class);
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
    public java.util.Optional<DcimRackCap> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimRackCapPO>()
                .eq(DcimRackCapPO::getTenantId, tenantId)
                .eq(DcimRackCapPO::getDelFlag, "0")
                .eq(DcimRackCapPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimRackCap.class));
    }

    @Override
    public java.util.List<DcimRackCap> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<DcimRackCapPO>()
                .eq(DcimRackCapPO::getTenantId, tenantId)
                .eq(DcimRackCapPO::getDelFlag, "0")
                .orderByDesc(DcimRackCapPO::getCreateTime)), DcimRackCap.class);
    }

    @Override
    public PageResult<DcimRackCap> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimRackCapPO> w = new LambdaQueryWrapper<DcimRackCapPO>()
                .eq(DcimRackCapPO::getTenantId, tenantId)
                .eq(DcimRackCapPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimRackCapPO::getRackCode, query.keyword());
        w.orderByDesc(DcimRackCapPO::getCreateTime);
        IPage<DcimRackCapPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimRackCap.class),
                page.getTotal(), pageNum, pageSize);
    }
}
