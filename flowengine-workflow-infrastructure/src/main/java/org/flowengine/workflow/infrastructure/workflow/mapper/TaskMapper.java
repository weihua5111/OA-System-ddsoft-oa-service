package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.workflow.infrastructure.workflow.persistence.TaskPO;

/**
 * 任务Mapper接口
 */
@Mapper
public interface TaskMapper extends BaseMapper<TaskPO> {

    /**
     * 根据任务ID查询
     */
    TaskPO selectByTaskId(@Param("taskId") String taskId);

    /**
     * 根据办理人查询任务列表
     */
    java.util.List<TaskPO> selectByAssignee(@Param("assignee") String assignee);

    /**
     * 根据候选用户查询任务列表
     */
    java.util.List<TaskPO> selectByCandidateUser(@Param("candidateUser") String candidateUser);

    /**
     * 根据流程实例ID查询任务列表
     */
    java.util.List<TaskPO> selectByProcessInstanceId(@Param("processInstanceId") String processInstanceId);

    /**
     * 根据流程定义Key查询任务列表
     */
    java.util.List<TaskPO> selectByDefinitionKey(@Param("definitionKey") String definitionKey);

    /**
     * 统计办理人任务数量
     */
    Long countByAssignee(@Param("assignee") String assignee);
}
