package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.DataOperationPO;
import org.apache.ibatis.annotations.Insert;

import java.util.List;

/**
 * 数据操作配置Mapper
 */
@Mapper
public interface DataOperationMapper extends BaseMapper<DataOperationPO> {

    @Select("SELECT * FROM fe_wf_data_operation WHERE definition_id = #{definitionId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY sort_order ASC, id ASC")
    List<DataOperationPO> selectByDefinitionId(@Param("definitionId") String definitionId);

    @Select("SELECT * FROM fe_wf_data_operation WHERE id = #{id} AND (del_flag = 0 OR del_flag IS NULL)")
    DataOperationPO selectById(@Param("id") Long id);

    @Select("SELECT * FROM fe_wf_data_operation WHERE step_id = #{stepId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY sort_order ASC, id ASC")
    List<DataOperationPO> selectByStepId(@Param("stepId") String stepId);

    @Select("SELECT * FROM fe_wf_data_operation WHERE definition_id = #{definitionId} AND trigger_timing = #{triggerTiming} AND (del_flag = 0 OR del_flag IS NULL) AND is_enabled = TRUE ORDER BY sort_order ASC, id ASC")
    List<DataOperationPO> selectByDefinitionIdAndTriggerTiming(@Param("definitionId") String definitionId, @Param("triggerTiming") String triggerTiming);

    @Select("SELECT * FROM fe_wf_data_operation WHERE proc_id = #{procId} AND trigger_timing = #{triggerTiming} AND (del_flag = 0 OR del_flag IS NULL) AND is_enabled = TRUE ORDER BY sort_order ASC, id ASC")
    List<DataOperationPO> selectByProcIdAndTriggerTiming(@Param("procId") String procId, @Param("triggerTiming") String triggerTiming);

    @Delete("UPDATE fe_wf_data_operation SET del_flag = 1 WHERE definition_id = #{definitionId}")
    int deleteByDefinitionId(@Param("definitionId") String definitionId);

    @Select("SELECT COUNT(*) FROM fe_wf_data_operation WHERE definition_id = #{definitionId} AND (del_flag = 0 OR del_flag IS NULL)")
    int countByDefinitionId(@Param("definitionId") String definitionId);

    @Select("SELECT * FROM fe_wf_data_operation WHERE definition_id = #{definitionId} AND operation_type = #{operationType} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY sort_order ASC, id ASC")
    List<DataOperationPO> selectByDefinitionIdAndType(@Param("definitionId") String definitionId, @Param("operationType") String operationType);
}
