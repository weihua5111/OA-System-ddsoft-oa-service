package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessInstancePO;

/**
 * 流程实例Mapper接口
 */
@Mapper
public interface ProcessInstanceMapper extends BaseMapper<ProcessInstancePO> {

    /**
     * 根据实例ID查询
     */
    ProcessInstancePO selectByInstanceId(@Param("instanceId") String instanceId);

    /**
     * 根据业务Key查询
     */
    ProcessInstancePO selectByBusinessKey(@Param("businessKey") String businessKey);

    /**
     * 根据发起人查询
     */
    java.util.List<ProcessInstancePO> selectByStartUserId(@Param("startUserId") String startUserId);

    /**
     * 根据流程定义Key查询
     */
    java.util.List<ProcessInstancePO> selectByDefinitionKey(@Param("definitionKey") String definitionKey);

    /**
     * 更新实例状态
     */
    int updateStatus(@Param("instanceId") String instanceId, @Param("status") String status);
}
