package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectTaskPO;

import java.util.List;

/**
 * OA项目任务Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface FeOaProjectTaskMapper extends BaseMapper<FeOaProjectTaskPO> {

    /**
     * 分页查询任务列表
     */
    IPage<FeOaProjectTaskPO> selectTaskPage(Page<?> page,
                                            @Param("projectId") String projectId,
                                            @Param("milestoneId") String milestoneId,
                                            @Param("keyword") String keyword,
                                            @Param("status") String status,
                                            @Param("assigneeId") String assigneeId);

    /**
     * 根据ID查询任务详情
     */
    FeOaProjectTaskPO selectTaskDetailById(@Param("id") String id);

    /**
     * 查询项目任务列表(不含分页)
     */
    List<FeOaProjectTaskPO> selectByProjectId(@Param("projectId") String projectId);

    /**
     * 查询里程碑任务列表
     */
    List<FeOaProjectTaskPO> selectByMilestoneId(@Param("milestoneId") String milestoneId);

    /**
     * 统计项目任务数量
     */
    long countByProjectId(@Param("projectId") String projectId);

    /**
     * 统计里程碑任务数量
     */
    long countByMilestoneId(@Param("milestoneId") String milestoneId);

    /**
     * 统计项目已完成任务数量
     */
    long countCompletedByProjectId(@Param("projectId") String projectId);

    /**
     * 根据项目ID删除任务
     */
    int deleteByProjectId(@Param("projectId") String projectId);

    /**
     * 更新任务状态
     */
    int updateTaskStatus(@Param("id") String id, @Param("status") String status, @Param("updateBy") String updateBy);

    /**
     * 更新任务进度
     */
    int updateTaskProgress(@Param("id") String id, @Param("progress") Integer progress, @Param("updateBy") String updateBy);

    /**
     * 分配任务
     */
    int assignTask(@Param("id") String id, @Param("assigneeId") String assigneeId, @Param("assigneeName") String assigneeName, @Param("assigneeImage") String assigneeImage, @Param("updateBy") String updateBy);

    /**
     * 查询用户待办任务
     */
    List<FeOaProjectTaskPO> selectTodoByUserId(@Param("userId") String userId, @Param("limit") int limit);
}
