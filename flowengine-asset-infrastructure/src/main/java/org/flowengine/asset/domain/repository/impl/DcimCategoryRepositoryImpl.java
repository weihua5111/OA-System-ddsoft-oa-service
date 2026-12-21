package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimCategory;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimCategoryRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimCategoryMapper;
import org.flowengine.infrastructure.asset.persistence.DcimCategoryPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimCategoryRepositoryImpl implements DcimCategoryRepository {

    private final DcimCategoryMapper mapper;

    @Override
    public DcimCategory save(DcimCategory entity) {
        DcimCategoryPO po = PoBridge.toPo(entity, DcimCategoryPO.class);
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
    public java.util.Optional<DcimCategory> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimCategoryPO>()
                .eq(DcimCategoryPO::getTenantId, tenantId)
                .eq(DcimCategoryPO::getDelFlag, "0")
                .eq(DcimCategoryPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimCategory.class));
    }

    @Override
    public java.util.List<DcimCategory> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<DcimCategoryPO>()
                .eq(DcimCategoryPO::getTenantId, tenantId)
                .eq(DcimCategoryPO::getDelFlag, "0")
                .orderByDesc(DcimCategoryPO::getCreateTime)), DcimCategory.class);
    }

    @Override
    public PageResult<DcimCategory> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimCategoryPO> w = new LambdaQueryWrapper<DcimCategoryPO>()
                .eq(DcimCategoryPO::getTenantId, tenantId)
                .eq(DcimCategoryPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimCategoryPO::getCategoryCode, query.keyword());
        w.orderByDesc(DcimCategoryPO::getCreateTime);
        IPage<DcimCategoryPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimCategory.class),
                page.getTotal(), pageNum, pageSize);
    }
}
