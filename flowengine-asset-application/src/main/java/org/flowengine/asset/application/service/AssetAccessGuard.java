package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.repository.AssetInfoRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Component;

/**
 * 资产归属校验。20261220-chenweihua：findById 不带租户与软删条件，
 * 详情、编辑、附件、标签入口统一走这里，防止跨租户或已删卡片被读写。
 */
@Component
@RequiredArgsConstructor
public class AssetAccessGuard {

    private final AssetInfoRepository infoRepository;

    public AssetInfo require(AssetContext ctx, Long id) {
        AssetInfo info = infoRepository.findById(id)
                .orElseThrow(() -> new ServiceException("[ASSET_002] 资产不存在或已删除"));
        if (!ctx.tenantId().equals(info.getTenantId()) || !"0".equals(info.getDelFlag())) {
            throw new ServiceException("[ASSET_002] 资产不存在或已删除");
        }
        return info;
    }
}
