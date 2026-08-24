package org.flowengine.admin.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.oa.entity.FeOaTaskEntity;

/**
 * OA任务Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface FeOaTaskMapper extends BaseMapper<FeOaTaskEntity> {

    /**
     * 分页查询任务列表
     */
    IPage<FeOaTaskEntity> selectTaskPage(Page<?> page, @Param("dto") Object dto);

    /**
     * 根据ID查询任务详情
     */
    FeOaTaskEntity selectTaskDetailById(@Param("id") String id);

    /**
     * 根据状态统计任务数量
     */
    long countByStatus(@Param("status") String status);

    /**
     * 根据项目ID统计任务数量
     */
    long countByProjectId(@Param("projectId") String projectId);

    /**
     * 统计逾期任务数量
     */
    long countOverdue();

    /**
     * 更新任务状态
     */
    int updateTaskStatus(@Param("id") String id, @Param("status") String status, @Param("updateBy") String updateBy);

    /**
     * 更新任务进度
     */
    int updateTaskProgress(@Param("id") String id, @Param("progress") Integer progress, @Param("updateBy") String updateBy);

    /**
     * 完成任务
     */
    int finishTask(@Param("id") String id, @Param("finishUserId") Long finishUserId,
                   @Param("finishUserName") String finishUserName, @Param("updateBy") String updateBy);
}
