package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepsettingUeditorPO;

/**
 * 步骤设置富文本编辑器Mapper - 对应 fe_wf_stepsetting_ueditor 表
 */
@Mapper
public interface StepsettingUeditorMapper extends BaseMapper<StepsettingUeditorPO> {

    /**
     * 根据流程ID和步骤ID查询富文本编辑器配置
     */
    StepsettingUeditorPO selectByProcIdAndStepId(
            @Param("procId") String procId,
            @Param("stepId") String stepId,
            @Param("formEditorId") String formEditorId);
}
