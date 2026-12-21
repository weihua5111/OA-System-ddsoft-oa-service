package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimSpaceNode;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimSpaceNodeRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimSpaceNodeMapper;
import org.flowengine.infrastructure.asset.persistence.DcimSpaceNodePO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimSpaceNodeRepositoryImpl implements DcimSpaceNodeRepository {

    private final DcimSpaceNodeMapper mapper;

    @Override
    public DcimSpaceNode save(DcimSpaceNode entity) {
        DcimSpaceNodePO po = PoBridge.toPo(entity, DcimSpaceNodePO.class);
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
    public java.util.Optional<DcimSpaceNode> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimSpaceNodePO>()
                .eq(DcimSpaceNodePO::getTenantId, tenantId)
                .eq(DcimSpaceNodePO::getDelFlag, "0")
                .eq(DcimSpaceNodePO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimSpaceNode.class));
    }

    @Override
    public java.util.List<DcimSpaceNode> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<DcimSpaceNodePO>()
                .eq(DcimSpaceNodePO::getTenantId, tenantId)
                .eq(DcimSpaceNodePO::getDelFlag, "0")
                .orderByDesc(DcimSpaceNodePO::getCreateTime)), DcimSpaceNode.class);
    }

    @Override
    public PageResult<DcimSpaceNode> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimSpaceNodePO> w = new LambdaQueryWrapper<DcimSpaceNodePO>()
                .eq(DcimSpaceNodePO::getTenantId, tenantId)
                .eq(DcimSpaceNodePO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimSpaceNodePO::getNodeName, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(DcimSpaceNodePO::getNodeType, query.status());
        if (query.refId() != null && !query.refId().isBlank()) w.eq(DcimSpaceNodePO::getParentId, Long.valueOf(query.refId()));
        w.orderByDesc(DcimSpaceNodePO::getCreateTime);
        IPage<DcimSpaceNodePO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimSpaceNode.class),
                page.getTotal(), pageNum, pageSize);
    }
}
