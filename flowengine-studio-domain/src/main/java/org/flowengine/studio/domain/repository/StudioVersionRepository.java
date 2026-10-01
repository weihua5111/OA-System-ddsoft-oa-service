package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioVersion;

import java.util.List;

/**
 * Studio 版本快照仓储接口（DDD Domain 层）
 *
 * @author chenweihua
 */
public interface StudioVersionRepository {

    /**
     * 查询某项目的版本列表。
     * 20260916-chenweihua: 不返回 snapshot 大字段，列表只需标签/时间/节点数。
     */
    List<StudioVersion> selectListByProject(Long projectId);

    /** 查询版本详情（含 snapshot） */
    StudioVersion selectById(Long id);

    /** 新增版本快照 */
    int insert(StudioVersion entity);

    /** 删除单个版本 */
    int deleteById(Long id);

    /** 查询某项目的版本总数（用于上限控制） */
    long countByProject(Long projectId);

    /** 删项目时级联逻辑删除该项目全部版本（G4-3） */
    int deleteByProjectId(Long projectId);
}
