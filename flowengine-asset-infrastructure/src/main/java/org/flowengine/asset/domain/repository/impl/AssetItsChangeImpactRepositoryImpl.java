package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetItsChangeImpact;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.asset.domain.model.repository.AssetItsChangeImpactRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetItsChangeImpactMapper;
import org.flowengine.infrastructure.asset.persistence.AssetItsChangeImpactPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

import org.flowengine.asset.domain.model.query.ItsChangeQuery;

@Repository
@RequiredArgsConstructor
public class AssetItsChangeImpactRepositoryImpl implements AssetItsChangeImpactRepository {

    private final AssetItsChangeImpactMapper mapper;

    @Override
    public AssetItsChangeImpact save(AssetItsChangeImpact entity) {
        AssetItsChangeImpactPO po = PoBridge.toPo(entity, AssetItsChangeImpactPO.class);
        if (po.getId() == null) {
            // 自定义雪花 ID 显式生成，避免依赖框架隐式填充造成的主键空值。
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
    public Optional<AssetItsChangeImpact> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetItsChangeImpactPO>()
                .eq(AssetItsChangeImpactPO::getTenantId, tenantId)
                .eq(AssetItsChangeImpactPO::getDelFlag, "0")
                .eq(AssetItsChangeImpactPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetItsChangeImpact.class));
    }
    @Override
    public List<AssetItsChangeImpact> findByAssetId(String tenantId, Long assetId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetItsChangeImpactPO>()
                .eq(AssetItsChangeImpactPO::getTenantId, tenantId)
                .eq(AssetItsChangeImpactPO::getDelFlag, "0")
                .eq(AssetItsChangeImpactPO::getAssetId, assetId)), AssetItsChangeImpact.class);
    }

    @Override
    public PageResult<AssetItsChangeImpact> selectPage(String tenantId, int pageNum, int pageSize, ItsChangeQuery query) {
        LambdaQueryWrapper<AssetItsChangeImpactPO> w = new LambdaQueryWrapper<AssetItsChangeImpactPO>()
                .eq(AssetItsChangeImpactPO::getTenantId, tenantId)
                .eq(AssetItsChangeImpactPO::getDelFlag, "0");
        if (query.assetId() != null && !query.assetId().isBlank()) w.eq(AssetItsChangeImpactPO::getAssetId, Long.valueOf(query.assetId()));
        if (query.impactLevel() != null && !query.impactLevel().isBlank()) w.eq(AssetItsChangeImpactPO::getImpactLevel, query.impactLevel());
        w.orderByDesc(AssetItsChangeImpactPO::getCreateTime);
        IPage<AssetItsChangeImpactPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetItsChangeImpact.class),
                page.getTotal(), pageNum, pageSize);
    }

}
