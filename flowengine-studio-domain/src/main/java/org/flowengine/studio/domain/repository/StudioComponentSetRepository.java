package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioComponentSet;

import java.util.List;

/**
 * Studio 组件集仓储接口（DDD Domain 层）
 *
 * @author chenweihua
 */
public interface StudioComponentSetRepository {

    /** 查询某项目的全部组件集 */
    List<StudioComponentSet> selectListByProject(Long projectId);

    /** 根据ID查询 */
    StudioComponentSet selectById(Long id);

    /** 新增 */
    int insert(StudioComponentSet entity);

    /** 更新 */
    int updateById(StudioComponentSet entity);

    /** 批量逻辑删除 */
    int deleteByIds(List<Long> ids);

    /** 删项目时级联逻辑删除该项目全部组件集（G4-3） */
    int deleteByProjectId(Long projectId);
}
