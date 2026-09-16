package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioAsset;

import java.util.List;

/**
 * Studio 素材仓储接口（DDD Domain 层）
 *
 * @author chenweihua
 */
public interface StudioAssetRepository {

    /** 查询某项目的素材列表（按类型可选过滤） */
    List<StudioAsset> selectListByProject(Long projectId, String assetType);

    /** 根据ID查询 */
    StudioAsset selectById(Long id);

    /** 新增 */
    int insert(StudioAsset entity);

    /** 批量逻辑删除 */
    int deleteByIds(List<Long> ids);
}
