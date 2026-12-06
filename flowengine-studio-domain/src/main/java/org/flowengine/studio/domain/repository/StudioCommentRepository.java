package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioComment;

import java.util.List;

/**
 * Studio 评论仓储接口（DDD Domain 层）
 *
 */
public interface StudioCommentRepository {

    /** 查询某项目的评论列表（可限定页面） */
    List<StudioComment> selectListByProject(Long projectId, Long pageId);

    /** 根据ID查询 */
    StudioComment selectById(Long id);

    /** 新增 */
    int insert(StudioComment entity);

    /** 更新（改内容 / 标记解决） */
    int updateById(StudioComment entity);

    /** 批量逻辑删除（删顶层评论时需连带其回复） */
    int deleteByIds(List<Long> ids);

    /** 查询某条评论的全部回复 */
    List<StudioComment> selectReplies(Long parentId);

    /** 删项目时级联逻辑删除该项目全部评论（G4-3） */
    int deleteByProjectId(Long projectId);

    /** 徽章数据集 badge_unread：未删除且未解决（resolved 空或非 "1"）的评论数 */
    long countUnresolvedByProject(Long projectId);
}
