package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.infrastructure.studio.mapper.StudioVisionAssetMapper;
import org.flowengine.infrastructure.studio.persistence.StudioVisionAssetPO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioVisionAssetConverter;
import org.flowengine.studio.domain.ai.vision.StudioVisionAsset;
import org.flowengine.studio.domain.ai.vision.StudioVisionAssetRepository;
import org.springframework.stereotype.Repository;

/**
 * 视觉复刻受管资产仓储实现（STUDIO-AI-21）。
 * 查询显式携带 tenant_id 条件，不依赖调用方上下文，保证跨租户不可读。
 */
@RequiredArgsConstructor
@Repository
public class StudioVisionAssetRepositoryImpl implements StudioVisionAssetRepository {

    private static final String NOT_DELETED = "0";

    private final StudioVisionAssetMapper mapper;

    @Override
    public int insert(StudioVisionAsset asset) {
        StudioVisionAssetPO po = StudioVisionAssetConverter.toPO(asset);
        int rows = mapper.insert(po);
        asset.setId(po.getId());
        return rows;
    }

    @Override
    public StudioVisionAsset selectByIdAndTenant(Long id, String tenantId) {
        if (id == null || tenantId == null || tenantId.isBlank()) {
            return null;
        }
        LambdaQueryWrapper<StudioVisionAssetPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioVisionAssetPO::getId, id)
                .eq(StudioVisionAssetPO::getTenantId, tenantId)
                .eq(StudioVisionAssetPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return StudioVisionAssetConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public StudioVisionAsset selectBySha256(String tenantId, String sha256) {
        if (tenantId == null || tenantId.isBlank() || sha256 == null || sha256.isBlank()) {
            return null;
        }
        LambdaQueryWrapper<StudioVisionAssetPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioVisionAssetPO::getTenantId, tenantId)
                .eq(StudioVisionAssetPO::getSha256, sha256)
                .eq(StudioVisionAssetPO::getDelFlag, NOT_DELETED)
                .orderByAsc(StudioVisionAssetPO::getId)
                .last("LIMIT 1");
        return StudioVisionAssetConverter.toDomain(mapper.selectOne(wrapper));
    }
}
