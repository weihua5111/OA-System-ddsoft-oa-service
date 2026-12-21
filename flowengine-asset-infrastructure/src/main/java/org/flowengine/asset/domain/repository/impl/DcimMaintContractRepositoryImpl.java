package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimMaintContract;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimMaintContractRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimMaintContractMapper;
import org.flowengine.infrastructure.asset.persistence.DcimMaintContractPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimMaintContractRepositoryImpl implements DcimMaintContractRepository {

    private final DcimMaintContractMapper mapper;

    @Override
    public DcimMaintContract save(DcimMaintContract entity) {
        DcimMaintContractPO po = PoBridge.toPo(entity, DcimMaintContractPO.class);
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
    public java.util.Optional<DcimMaintContract> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimMaintContractPO>()
                .eq(DcimMaintContractPO::getTenantId, tenantId)
                .eq(DcimMaintContractPO::getDelFlag, "0")
                .eq(DcimMaintContractPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimMaintContract.class));
    }

    @Override
    public java.util.List<DcimMaintContract> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<DcimMaintContractPO>()
                .eq(DcimMaintContractPO::getTenantId, tenantId)
                .eq(DcimMaintContractPO::getDelFlag, "0")
                .orderByDesc(DcimMaintContractPO::getCreateTime)), DcimMaintContract.class);
    }

    @Override
    public PageResult<DcimMaintContract> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimMaintContractPO> w = new LambdaQueryWrapper<DcimMaintContractPO>()
                .eq(DcimMaintContractPO::getTenantId, tenantId)
                .eq(DcimMaintContractPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimMaintContractPO::getContractNo, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(DcimMaintContractPO::getStatus, query.status());
        w.orderByDesc(DcimMaintContractPO::getCreateTime);
        IPage<DcimMaintContractPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimMaintContract.class),
                page.getTotal(), pageNum, pageSize);
    }
}
