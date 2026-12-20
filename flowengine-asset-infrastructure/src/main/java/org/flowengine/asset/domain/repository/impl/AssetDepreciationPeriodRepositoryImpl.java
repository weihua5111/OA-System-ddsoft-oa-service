package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetDepreciationPeriod;
import org.flowengine.asset.domain.model.query.DepreciationPeriodQuery;
import org.flowengine.asset.domain.model.repository.AssetDepreciationPeriodRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetDepreciationPeriodMapper;
import org.flowengine.infrastructure.asset.persistence.AssetDepreciationPeriodPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetDepreciationPeriodRepositoryImpl implements AssetDepreciationPeriodRepository {

    private final AssetDepreciationPeriodMapper mapper;

    @Override
    public AssetDepreciationPeriod save(AssetDepreciationPeriod entity) {
        AssetDepreciationPeriodPO po = PoBridge.toPo(entity, AssetDepreciationPeriodPO.class);
        if (po.getId() == null) {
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
    public Optional<AssetDepreciationPeriod> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetDepreciationPeriodPO>()
                .eq(AssetDepreciationPeriodPO::getTenantId, tenantId)
                .eq(AssetDepreciationPeriodPO::getDelFlag, "0")
                .eq(AssetDepreciationPeriodPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetDepreciationPeriod.class));
    }

    @Override
    public Optional<AssetDepreciationPeriod> findByPeriod(String tenantId, String period) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetDepreciationPeriodPO>()
                .eq(AssetDepreciationPeriodPO::getTenantId, tenantId)
                .eq(AssetDepreciationPeriodPO::getDelFlag, "0")
                .eq(AssetDepreciationPeriodPO::getPeriod, period)
                )).map(po -> PoBridge.toDomain(po, AssetDepreciationPeriod.class));
    }

    @Override
    public PageResult<AssetDepreciationPeriod> selectPage(String tenantId, int pageNum, int pageSize, DepreciationPeriodQuery query) {
        LambdaQueryWrapper<AssetDepreciationPeriodPO> w = new LambdaQueryWrapper<AssetDepreciationPeriodPO>()
                .eq(AssetDepreciationPeriodPO::getTenantId, tenantId)
                .eq(AssetDepreciationPeriodPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetDepreciationPeriodPO::getPeriod, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetDepreciationPeriodPO::getStatus, query.status());
        w.orderByDesc(AssetDepreciationPeriodPO::getCreateTime);
        IPage<AssetDepreciationPeriodPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetDepreciationPeriod.class),
                page.getTotal(), pageNum, pageSize);
    }
}
