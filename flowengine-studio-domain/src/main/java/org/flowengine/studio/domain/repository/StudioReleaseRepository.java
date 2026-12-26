package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioRelease;

import java.util.List;

/**
 * Studio 发布/导出记录仓储（领域端口）。
 */
public interface StudioReleaseRepository {

    /** 按ID查询（含 snapshot）。 */
    StudioRelease selectById(Long id);

    /** 查询项目最近的发布/导出记录（不含 snapshot 大字段）。 */
    List<StudioRelease> selectListByProject(Long projectId, String kind, int limit);

    /** 新增记录，ID 回写实体。 */
    int insert(StudioRelease release);

    /**
     * 把项目当前 ACTIVE 的同类记录置为 SUPERSEDED（发布新版本/回退时调用）。
     *
     * @return 影响行数
     */
    int supersedeActive(Long projectId, String kind);

    /** 项目级联删除（逻辑删除）。 */
    int deleteByProjectId(Long projectId);
}