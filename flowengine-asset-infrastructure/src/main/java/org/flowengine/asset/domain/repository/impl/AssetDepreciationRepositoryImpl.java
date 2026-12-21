package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetDepreciation;
import org.flowengine.asset.domain.model.query.DepreciationQuery;
import org.flowengine.asset.domain.model.repository.AssetDepreciationRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetDepreciationMapper;
import org.flowengine.infrastructure.asset.persistence.AssetDepreciationPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetDepreciationRepositoryImpl implements AssetDepreciationRepository {

    private final AssetDepreciationMapper mapper;

    @Override
    public AssetDepreciation save(AssetDepreciation entity) {
        AssetDepreciationPO po = PoBridge.toPo(entity, AssetDepreciationPO.class);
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
    public Optional<AssetDepreciation> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetDepreciationPO>()
                .eq(AssetDepreciationPO::getTenantId, tenantId)
                .eq(AssetDepreciationPO::getDelFlag, "0")
                .eq(AssetDepreciationPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetDepreciation.class));
    }

    @Override
    public List<AssetDepreciation> findByPeriod(String tenantId, String period) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetDepreciationPO>()
                .eq(AssetDepreciationPO::getTenantId, tenantId)
                .eq(AssetDepreciationPO::getDelFlag, "0")
                .eq(AssetDepreciationPO::getPeriod, period)
                ), AssetDepreciation.class);
    }
    @Override
    public List<AssetDepreciation> findByAssetId(String tenantId, Long assetId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetDepreciationPO>()
                .eq(AssetDepreciationPO::getTenantId, tenantId)
                .eq(AssetDepreciationPO::getDelFlag, "0")
                .eq(AssetDepreciationPO::getAssetId, assetId)
                .orderByDesc(AssetDepreciationPO::getPeriod)
                ), AssetDepreciation.class);
    }

    @Override
    public Optional<AssetDepreciation> findByPeriodAndAssetId(String tenantId, String period, Long assetId) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetDepreciationPO>()
                .eq(AssetDepreciationPO::getTenantId, tenantId)
                .eq(AssetDepreciationPO::getDelFlag, "0")
                .eq(AssetDepreciationPO::getPeriod, period)
                .eq(AssetDepreciationPO::getAssetId, assetId)
                )).map(po -> PoBridge.toDomain(po, AssetDepreciation.class));
    }

    @Override
    public PageResult<AssetDepreciation> selectPage(String tenantId, int pageNum, int pageSize, DepreciationQuery query) {
        LambdaQueryWrapper<AssetDepreciationPO> w = new LambdaQueryWrapper<AssetDepreciationPO>()
                .eq(AssetDepreciationPO::getTenantId, tenantId)
                .eq(AssetDepreciationPO::getDelFlag, "0");
        if (query.period() != null && !query.period().isBlank()) w.eq(AssetDepreciationPO::getPeriod, query.period());
        if (query.postStatus() != null && !query.postStatus().isBlank()) w.eq(AssetDepreciationPO::getPostStatus, query.postStatus());
        if (query.assetNo() != null && !query.assetNo().isBlank()) w.eq(AssetDepreciationPO::getAssetNo, query.assetNo());
        w.orderByDesc(AssetDepreciationPO::getCreateTime);
        IPage<AssetDepreciationPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetDepreciation.class),
                page.getTotal(), pageNum, pageSize);
    }
}
