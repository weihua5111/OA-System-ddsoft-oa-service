package org.flowengine.studio.domain.ai.vision;

/**
 * Studio 视觉复刻受管资产仓储（领域端口）。
 * <p>
 * 20261227-chenweihua STUDIO-AI-21：所有查询均带租户隔离条件，跨租户不可见。
 */
public interface StudioVisionAssetRepository {

    /** 新增资产登记，主键回写实体。 */
    int insert(StudioVisionAsset asset);

    /** 按主键 + 租户查询（跨租户返回 null）。 */
    StudioVisionAsset selectByIdAndTenant(Long id, String tenantId);

    /** 按租户 + sha256 查询已存在资产（用于同租户去重）。 */
    StudioVisionAsset selectBySha256(String tenantId, String sha256);
}
