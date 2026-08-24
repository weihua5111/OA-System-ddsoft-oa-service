package org.flowengine.appbusiness.persistence.oaproject.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.appbusiness.persistence.oaproject.task.dto.OaTaskQueryDTO;
import org.flowengine.appbusiness.persistence.oaproject.task.po.OaTaskPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * OA任务Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskMapper extends BaseMapper<OaTaskPO> {

    /**
     * 分页查询任务列表
     */
    IPage<OaTaskPO> selectTaskPage(Page<OaTaskPO> page, @Param("dto") OaTaskQueryDTO dto);

    /**
     * 根据ID查询任务详情
     */
    OaTaskPO selectTaskById(@Param("id") Long id);

    /**
     * 根据任务流水号查询
     */
    OaTaskPO selectTaskByTaskNo(@Param("taskNo") String taskNo);

    /**
     * 查询子任务列表
     */
    List<OaTaskPO> selectChildTasks(@Param("parentId") Long parentId);

    /**
     * 查询项目下所有任务
     */
    List<OaTaskPO> selectTasksByProjectId(@Param("projectId") Long projectId);

    /**
     * 查询负责人下的所有任务
     */
    List<OaTaskPO> selectTasksByExecutorId(@Param("executorId") Long executorId);

    /**
     * 查询创建者的所有任务
     */
    List<OaTaskPO> selectTasksByCreatorId(@Param("createBy") Long createBy);

    /**
     * 统计任务数量
     */
    Long countTasks(@Param("dto") OaTaskQueryDTO dto);

    /**
     * 查询已超时的任务
     */
    List<OaTaskPO> selectOverdueTasks(@Param("deadline") LocalDateTime deadline);

    /**
     * 批量更新任务状态
     */
    int batchUpdateStatus(@Param("ids") List<Long> ids, @Param("status") Integer status);

    /**
     * 批量更新任务进度
     */
    int batchUpdateProgress(@Param("ids") List<Long> ids, @Param("progress") Integer progress);

    /**
     * 根据状态统计任务数量
     */
    Long countByStatus(@Param("status") Integer status);

    /**
     * 根据状态列表统计
     */
    Long countByStatusList(@Param("statusList") List<Integer> statusList);

    /**
     * 查询任务树（父子结构）
     */
    List<OaTaskPO> selectTaskTree(@Param("parentId") Long parentId);
}
