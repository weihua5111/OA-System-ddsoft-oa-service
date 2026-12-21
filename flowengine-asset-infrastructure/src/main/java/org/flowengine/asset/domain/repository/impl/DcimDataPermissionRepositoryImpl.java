package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimDataPermission;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimDataPermissionRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimDataPermissionMapper;
import org.flowengine.infrastructure.asset.persistence.DcimDataPermissionPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimDataPermissionRepositoryImpl implements DcimDataPermissionRepository {

    private final DcimDataPermissionMapper mapper;

    @Override
    public DcimDataPermission save(DcimDataPermission entity) {
        DcimDataPermissionPO po = PoBridge.toPo(entity, DcimDataPermissionPO.class);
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
    public java.util.Optional<DcimDataPermission> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimDataPermissionPO>()
                .eq(DcimDataPermissionPO::getTenantId, tenantId)
                .eq(DcimDataPermissionPO::getDelFlag, "0")
                .eq(DcimDataPermissionPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimDataPermission.class));
    }

    @Override
    public java.util.List<DcimDataPermission> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<DcimDataPermissionPO>()
                .eq(DcimDataPermissionPO::getTenantId, tenantId)
                .eq(DcimDataPermissionPO::getDelFlag, "0")
                .orderByDesc(DcimDataPermissionPO::getCreateTime)), DcimDataPermission.class);
    }

    @Override
    public PageResult<DcimDataPermission> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimDataPermissionPO> w = new LambdaQueryWrapper<DcimDataPermissionPO>()
                .eq(DcimDataPermissionPO::getTenantId, tenantId)
                .eq(DcimDataPermissionPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimDataPermissionPO::getRole, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(DcimDataPermissionPO::getScope, query.status());
        w.orderByDesc(DcimDataPermissionPO::getCreateTime);
        IPage<DcimDataPermissionPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimDataPermission.class),
                page.getTotal(), pageNum, pageSize);
    }
}
