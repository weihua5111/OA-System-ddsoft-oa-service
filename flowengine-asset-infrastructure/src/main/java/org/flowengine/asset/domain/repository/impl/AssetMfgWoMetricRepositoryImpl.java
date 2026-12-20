package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetMfgWoMetric;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.asset.domain.model.repository.AssetMfgWoMetricRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetMfgWoMetricMapper;
import org.flowengine.infrastructure.asset.persistence.AssetMfgWoMetricPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

import org.flowengine.asset.domain.model.query.MfgWoMetricQuery;

@Repository
@RequiredArgsConstructor
public class AssetMfgWoMetricRepositoryImpl implements AssetMfgWoMetricRepository {

    private final AssetMfgWoMetricMapper mapper;

    @Override
    public AssetMfgWoMetric save(AssetMfgWoMetric entity) {
        AssetMfgWoMetricPO po = PoBridge.toPo(entity, AssetMfgWoMetricPO.class);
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
    public Optional<AssetMfgWoMetric> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetMfgWoMetricPO>()
                .eq(AssetMfgWoMetricPO::getTenantId, tenantId)
                .eq(AssetMfgWoMetricPO::getDelFlag, "0")
                .eq(AssetMfgWoMetricPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetMfgWoMetric.class));
    }
    @Override
    public List<AssetMfgWoMetric> findByAssetBetween(String tenantId, Long assetId,
                                                     java.time.LocalDateTime from, java.time.LocalDateTime to) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetMfgWoMetricPO>()
                .eq(AssetMfgWoMetricPO::getTenantId, tenantId)
                .eq(AssetMfgWoMetricPO::getDelFlag, "0")
                .eq(assetId != null, AssetMfgWoMetricPO::getAssetId, assetId)
                .ge(from != null, AssetMfgWoMetricPO::getStartTime, from)
                .le(to != null, AssetMfgWoMetricPO::getStartTime, to)), AssetMfgWoMetric.class);
    }

    @Override
    public PageResult<AssetMfgWoMetric> selectPage(String tenantId, int pageNum, int pageSize, MfgWoMetricQuery query) {
        LambdaQueryWrapper<AssetMfgWoMetricPO> w = new LambdaQueryWrapper<AssetMfgWoMetricPO>()
                .eq(AssetMfgWoMetricPO::getTenantId, tenantId)
                .eq(AssetMfgWoMetricPO::getDelFlag, "0");
        if (query.assetId() != null && !query.assetId().isBlank()) w.eq(AssetMfgWoMetricPO::getAssetId, Long.valueOf(query.assetId()));
        if (query.woId() != null && !query.woId().isBlank()) w.eq(AssetMfgWoMetricPO::getWoId, query.woId());
        w.orderByDesc(AssetMfgWoMetricPO::getCreateTime);
        IPage<AssetMfgWoMetricPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetMfgWoMetric.class),
                page.getTotal(), pageNum, pageSize);
    }

}
