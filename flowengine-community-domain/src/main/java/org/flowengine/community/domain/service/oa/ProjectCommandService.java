package org.flowengine.community.domain.service.oa;

import java.util.List;
import java.util.Map;

/**
 * OA项目辅助实体命令服务（Domain Service）
 * <p>
 * 提供项目相关的辅助实体（阶段、评论、点赞、里程碑、任务等）的写操作接口，
 * 解耦 Application 层与 Infrastructure 层的 Mapper 依赖。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface ProjectCommandService {

    // ==================== 阶段命令 ====================

    /**
     * 保存项目阶段（Map包含字段：id, projectId, parentStageId, stageName, description, managerId, managerName,
     * workHour, startDate, endDate, progress, sort, createBy, createTime, updateBy, updateTime, delFlag等）
     */
    void saveStage(Map<String, Object> stage);

    /**
     * 删除项目所有阶段
     */
    void deleteStagesByProjectId(String projectId);

    // ==================== 评论命令 ====================

    /**
     * 保存项目评论
     */
    void saveComment(Map<String, Object> comment);

    /**
     * 根据项目ID查询评论列表
     */
    List<Map<String, Object>> findCommentsByProjectId(String projectId);

    // ==================== 点赞命令 ====================

    /**
     * 保存项目点赞
     */
    void saveLike(Map<String, Object> like);

    /**
     * 检查用户是否已点赞
     */
    boolean hasUserLiked(String projectId, String userId);

    /**
     * 取消点赞
     */
    void deleteLikeByProjectIdAndUserId(String projectId, String userId);

    // ==================== 里程碑命令 ====================

    /**
     * 查询里程碑列表
     */
    List<Map<String, Object>> findMilestonesByProjectId(String projectId);

    // ==================== 任务命令 ====================

    /**
     * 删除项目所有任务
     */
    void deleteTasksByProjectId(String projectId);
}