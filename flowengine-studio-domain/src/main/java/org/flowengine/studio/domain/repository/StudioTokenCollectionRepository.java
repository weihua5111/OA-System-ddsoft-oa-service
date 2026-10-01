package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioTokenCollection;

import java.util.List;

/**
 * Studio 变量集合仓储接口（DDD Domain 层）
 *
 * @author chenweihua
 */
public interface StudioTokenCollectionRepository {

    /** 查询某项目的全部变量集合 */
    List<StudioTokenCollection> selectListByProject(Long projectId);

    /** 根据ID查询 */
    StudioTokenCollection selectById(Long id);

    /** 新增 */
    int insert(StudioTokenCollection entity);

    /** 更新 */
    int updateById(StudioTokenCollection entity);

    /** 批量逻辑删除 */
    int deleteByIds(List<Long> ids);

    /** 删项目时级联逻辑删除该项目全部变量集合（G4-3） */
    int deleteByProjectId(Long projectId);
}
