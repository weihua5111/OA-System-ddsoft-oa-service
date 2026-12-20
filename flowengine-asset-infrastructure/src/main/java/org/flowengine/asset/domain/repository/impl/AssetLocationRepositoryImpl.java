package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetLocation;
import org.flowengine.asset.domain.model.query.LocationQuery;
import org.flowengine.asset.domain.model.repository.AssetLocationRepository;
import org.flowengine.infrastructure.asset.mapper.AssetInfoMapper;
import org.flowengine.infrastructure.asset.mapper.AssetLocationMapper;
import org.flowengine.infrastructure.asset.persistence.AssetInfoPO;
import org.flowengine.infrastructure.asset.persistence.AssetLocationPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetLocationRepositoryImpl implements AssetLocationRepository {

    private final AssetLocationMapper mapper;
    private final AssetInfoMapper assetInfoMapper;

    @Override
    public AssetLocation save(AssetLocation location) {
        AssetLocationPO po = PoBridge.toPo(location, AssetLocationPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            int expected = location.getRevision() == null ? 0 : location.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 位置已被他人修改，请刷新后重试");
            }
        }
        location.setId(po.getId());
        return location;
    }

    @Override
    public Optional<AssetLocation> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id))
                .map(po -> PoBridge.toDomain(po, AssetLocation.class));
    }

    @Override
    public List<AssetLocation> findAll(String tenantId, LocationQuery query) {
        LambdaQueryWrapper<AssetLocationPO> w = new LambdaQueryWrapper<AssetLocationPO>()
                .eq(AssetLocationPO::getTenantId, tenantId)
                .eq(AssetLocationPO::getDelFlag, "0");
        if (query.parentId() != null) {
            w.eq(AssetLocationPO::getParentId, query.parentId());
        }
        if (query.status() != null && !query.status().isBlank()) {
            w.eq(AssetLocationPO::getStatus, query.status());
        }
        if (query.type() != null && !query.type().isBlank()) {
            w.eq(AssetLocationPO::getLocationType, query.type());
        }
        if (query.keyword() != null && !query.keyword().isBlank()) {
            w.like(AssetLocationPO::getLocationName, query.keyword());
        }
        w.orderByAsc(AssetLocationPO::getSortOrder);
        return PoBridge.toDomains(mapper.selectList(w), AssetLocation.class);
    }

    @Override
    public List<AssetLocation> findByIds(String tenantId, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetLocationPO>()
                .eq(AssetLocationPO::getTenantId, tenantId)
                .eq(AssetLocationPO::getDelFlag, "0")
                .in(AssetLocationPO::getId, ids)), AssetLocation.class);
    }

    @Override
    public int countChildren(String tenantId, Long parentId) {
        return mapper.selectCount(new LambdaQueryWrapper<AssetLocationPO>()
                .eq(AssetLocationPO::getTenantId, tenantId)
                .eq(AssetLocationPO::getDelFlag, "0")
                .eq(AssetLocationPO::getParentId, parentId)).intValue();
    }

    @Override
    public long countAssets(String tenantId, List<Long> locationIds) {
        if (locationIds == null || locationIds.isEmpty()) {
            return 0L;
        }
        return assetInfoMapper.selectCount(new LambdaQueryWrapper<AssetInfoPO>()
                .eq(AssetInfoPO::getTenantId, tenantId)
                .eq(AssetInfoPO::getDelFlag, "0")
                .in(AssetInfoPO::getLocationId, locationIds));
    }

    @Override
    public void logicalDeleteById(Long id) {
        mapper.update(new AssetLocationPO(), new LambdaUpdateWrapper<AssetLocationPO>()
                .eq(AssetLocationPO::getId, id)
                .set(AssetLocationPO::getDelFlag, "1"));
    }
}
