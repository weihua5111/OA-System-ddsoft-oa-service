package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepInstancePO;

/**
 * 步骤实例Mapper接口
 */
@Mapper
public interface StepInstanceMapper extends BaseMapper<StepInstancePO> {

    /**
     * 根据步骤实例ID查询
     */
    StepInstancePO selectByStepInstanceId(@Param("stepInstanceId") String stepInstanceId);

    /**
     * 根据流程实例ID查询所有步骤实例
     */
    java.util.List<StepInstancePO> selectByProcessInstanceId(@Param("processInstanceId") String processInstanceId);

    /**
     * 根据当前步骤查询
     */
    StepInstancePO selectCurrentByProcessInstanceId(@Param("processInstanceId") String processInstanceId);
}
