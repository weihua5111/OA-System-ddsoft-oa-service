package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioCanvas;

import java.util.List;

/**
 * Studio 画布仓储（文档 17 N1 / N3 回收站）
 *
 * @author chenweihua
 */
public interface StudioCanvasRepository {

    /** 项目下未进回收站、未逻辑删除的画布，按 sort_order */
    List<StudioCanvas> selectListByProject(Long projectId);

    /** 项目下回收站画布（deleted_at 非空、未逻辑删除），按删除时间倒序 */
    List<StudioCanvas> selectTrashByProject(Long projectId);

    StudioCanvas selectById(Long id);

    /**
     * 批量查询画布（仅过滤逻辑删除，含回收站；G4-5 按项目分组计数用）。
     * 返回顺序与入参无关，调用方需自行按 projectId 分组。
     */
    List<StudioCanvas> selectByIds(List<Long> ids);

    int insert(StudioCanvas entity);

    int updateById(StudioCanvas entity);

    /** 乐观锁更新元信息（名称 / 尺寸 / 背景） */
    int updateWithRevision(StudioCanvas entity);

    int updateSortOrder(Long id, Integer sortOrder);

    Integer selectMaxSortOrder(Long projectId);

    /** 项目下活跃画布的最大修订号（preview-bundle ETag 校验用；20261008-chenweihua 修复画布尺寸变更不失效缓存） */
    Integer selectMaxRevisionByProject(Long projectId);

    /** 活跃画布数量（未进回收站） */
    int countActiveByProject(Long projectId);

    /** 软进回收站：写 deleted_at */
    int softDeleteByIds(List<Long> ids);

    /** 从回收站恢复：清空 deleted_at */
    int restoreByIds(List<Long> ids);

    /** 回收站彻底删除：del_flag=1 */
    int purgeByIds(List<Long> ids);

    /** 删项目时级联逻辑删除全部画布 */
    int deleteByProjectId(Long projectId);

    /**
     * 将指定文件夹下活跃画布的 folder_id 置空（删夹回根；文档 17 C9）。
     * folderId 可为 null（清根下无操作）。
     */
    int clearFolderId(Long folderId);

    /**
     * 设置画布归属文件夹；folderId=null 表示移回根级。
     * 可绕过 updateWithRevision 里「null 不写」的限制。
     */
    int updateFolderId(Long canvasId, Long folderId);
}
