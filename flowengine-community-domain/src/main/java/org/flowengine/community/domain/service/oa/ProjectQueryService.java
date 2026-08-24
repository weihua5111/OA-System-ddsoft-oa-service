package org.flowengine.community.domain.service.oa;

import java.util.List;
import java.util.Map;

/**
 * OA项目辅助实体查询服务（Domain Service）
 * <p>
 * 提供项目相关的辅助实体（阶段、里程碑、任务等）的查询接口，
 * 解耦 Application 层与 Infrastructure 层的 Mapper 依赖。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface ProjectQueryService {

    /**
     * 根据项目ID查询阶段列表
     */
    List<Map<String, Object>> findStagesByProjectId(String projectId);

    /**
     * 根据里程碑ID查询任务列表
     */
    List<Map<String, Object>> findTasksByMilestoneId(String milestoneId);

    /**
     * 根据项目ID查询任务列表
     */
    List<Map<String, Object>> findTasksByProjectId(String projectId);

    /**
     * 根据项目ID查询里程碑列表
     */
    List<Map<String, Object>> findMilestonesByProjectId(String projectId);

    /**
     * 查询项目最新里程碑
     */
    Map<String, Object> findLatestMilestone(String projectId);

    /**
     * 检查用户是否已点赞项目
     */
    boolean isProjectLikedByUser(String projectId, String userId);
}