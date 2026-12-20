package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetItsCiRelation;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.asset.domain.model.repository.AssetItsCiRelationRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetItsCiRelationMapper;
import org.flowengine.infrastructure.asset.persistence.AssetItsCiRelationPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

import org.flowengine.asset.domain.model.query.ItsCiRelationQuery;

@Repository
@RequiredArgsConstructor
public class AssetItsCiRelationRepositoryImpl implements AssetItsCiRelationRepository {

    private final AssetItsCiRelationMapper mapper;

    @Override
    public AssetItsCiRelation save(AssetItsCiRelation entity) {
        AssetItsCiRelationPO po = PoBridge.toPo(entity, AssetItsCiRelationPO.class);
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
    public Optional<AssetItsCiRelation> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetItsCiRelationPO>()
                .eq(AssetItsCiRelationPO::getTenantId, tenantId)
                .eq(AssetItsCiRelationPO::getDelFlag, "0")
                .eq(AssetItsCiRelationPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetItsCiRelation.class));
    }
    @Override
    public List<AssetItsCiRelation> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetItsCiRelationPO>()
                .eq(AssetItsCiRelationPO::getTenantId, tenantId)
                .eq(AssetItsCiRelationPO::getDelFlag, "0")
                .eq(AssetItsCiRelationPO::getStatus, "ACTIVE")), AssetItsCiRelation.class);
    }

    @Override
    public List<AssetItsCiRelation> findByFromAssetId(String tenantId, Long assetId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetItsCiRelationPO>()
                .eq(AssetItsCiRelationPO::getTenantId, tenantId)
                .eq(AssetItsCiRelationPO::getDelFlag, "0")
                .eq(AssetItsCiRelationPO::getFromAssetId, assetId)), AssetItsCiRelation.class);
    }

    @Override
    public PageResult<AssetItsCiRelation> selectPage(String tenantId, int pageNum, int pageSize, ItsCiRelationQuery query) {
        LambdaQueryWrapper<AssetItsCiRelationPO> w = new LambdaQueryWrapper<AssetItsCiRelationPO>()
                .eq(AssetItsCiRelationPO::getTenantId, tenantId)
                .eq(AssetItsCiRelationPO::getDelFlag, "0");
        if (query.fromAssetId() != null && !query.fromAssetId().isBlank()) w.eq(AssetItsCiRelationPO::getFromAssetId, Long.valueOf(query.fromAssetId()));
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetItsCiRelationPO::getStatus, query.status());
        w.orderByDesc(AssetItsCiRelationPO::getCreateTime);
        IPage<AssetItsCiRelationPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetItsCiRelation.class),
                page.getTotal(), pageNum, pageSize);
    }

}
