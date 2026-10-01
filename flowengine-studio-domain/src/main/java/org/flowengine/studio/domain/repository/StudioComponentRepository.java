package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioComponent;

import java.util.List;

/**
 * Studio 组件仓储接口（DDD Domain 层）
 *
 * @author chenweihua
 */
public interface StudioComponentRepository {

    /** 查询某项目的全部组件定义 */
    List<StudioComponent> selectListByProject(Long projectId);

    /** 查询某组件集下的全部变体成员 */
    List<StudioComponent> selectListBySet(Long setId);

    /** 根据ID查询 */
    StudioComponent selectById(Long id);

    /** 新增 */
    int insert(StudioComponent entity);

    /** 更新 */
    int updateById(StudioComponent entity);

    /** 批量逻辑删除 */
    int deleteByIds(List<Long> ids);

    /** 删项目时级联逻辑删除该项目全部组件（G4-3） */
    int deleteByProjectId(Long projectId);
}
