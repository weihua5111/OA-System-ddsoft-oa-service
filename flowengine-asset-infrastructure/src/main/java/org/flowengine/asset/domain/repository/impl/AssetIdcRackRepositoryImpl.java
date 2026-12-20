package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetIdcRack;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.asset.domain.model.repository.AssetIdcRackRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetIdcRackMapper;
import org.flowengine.infrastructure.asset.persistence.AssetIdcRackPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

import org.flowengine.asset.domain.model.query.IdcRackQuery;

@Repository
@RequiredArgsConstructor
public class AssetIdcRackRepositoryImpl implements AssetIdcRackRepository {

    private final AssetIdcRackMapper mapper;

    @Override
    public AssetIdcRack save(AssetIdcRack entity) {
        AssetIdcRackPO po = PoBridge.toPo(entity, AssetIdcRackPO.class);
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
    public Optional<AssetIdcRack> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetIdcRackPO>()
                .eq(AssetIdcRackPO::getTenantId, tenantId)
                .eq(AssetIdcRackPO::getDelFlag, "0")
                .eq(AssetIdcRackPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetIdcRack.class));
    }
    @Override
    public Optional<AssetIdcRack> findByRackCode(String tenantId, String rackCode) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetIdcRackPO>()
                .eq(AssetIdcRackPO::getTenantId, tenantId)
                .eq(AssetIdcRackPO::getDelFlag, "0")
                .eq(AssetIdcRackPO::getRackCode, rackCode)))
                .map(po -> PoBridge.toDomain(po, AssetIdcRack.class));
    }

    @Override
    public PageResult<AssetIdcRack> selectPage(String tenantId, int pageNum, int pageSize, IdcRackQuery query) {
        LambdaQueryWrapper<AssetIdcRackPO> w = new LambdaQueryWrapper<AssetIdcRackPO>()
                .eq(AssetIdcRackPO::getTenantId, tenantId)
                .eq(AssetIdcRackPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetIdcRackPO::getRackCode, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetIdcRackPO::getStatus, query.status());
        w.orderByDesc(AssetIdcRackPO::getCreateTime);
        IPage<AssetIdcRackPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetIdcRack.class),
                page.getTotal(), pageNum, pageSize);
    }

}
