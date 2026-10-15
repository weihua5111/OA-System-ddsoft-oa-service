package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.flowengine.workflow.infrastructure.workflow.persistence.step.StepOperationConfigPO;

import java.util.List;

/**
 * 步骤操作配置Mapper
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface StepOperationConfigMapper extends BaseMapper<StepOperationConfigPO> {

    /**
     * 根据步骤ID查询操作配置列表
     */
    @Select("SELECT * FROM fe_wf_step_operation_config WHERE step_id = #{stepId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY sort_order ASC")
    List<StepOperationConfigPO> selectByStepId(@Param("stepId") String stepId);

    /**
     * 根据定义ID查询操作配置列表
     */
    @Select("SELECT * FROM fe_wf_step_operation_config WHERE definition_id = #{definitionId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY sort_order ASC")
    List<StepOperationConfigPO> selectByDefinitionId(@Param("definitionId") String definitionId);

    /**
     * 按 definitionId 批量取操作配置。
     * 任务列表原本对每条任务查一次这里会打满 N 次库；批量取回后由调用方按 stepId 归组。
     * 排序按 definition_id、step_id、sort_order，保证与单条查询的 ORDER BY sort_order ASC 结果顺序一致。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    @Select("<script>" +
            "SELECT * FROM fe_wf_step_operation_config WHERE definition_id IN " +
            "<foreach collection='definitionIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY definition_id, step_id, sort_order ASC" +
            "</script>")
    List<StepOperationConfigPO> selectByDefinitionIds(@Param("definitionIds") List<String> definitionIds);

    /**
     * 根据定义ID和步骤ID查询操作配置列表
     */
    @Select("SELECT * FROM fe_wf_step_operation_config WHERE definition_id = #{definitionId} AND step_id = #{stepId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY sort_order ASC")
    List<StepOperationConfigPO> selectByDefinitionIdAndStepId(@Param("definitionId") String definitionId, @Param("stepId") String stepId);

    /**
     * 根据主键查询操作配置
     */
    @Select("SELECT * FROM fe_wf_step_operation_config WHERE config_id = #{configId} AND (del_flag = 0 OR del_flag IS NULL)")
    StepOperationConfigPO selectByConfigId(@Param("configId") Long configId);

    /**
     * 获取启用的操作配置列表
     */
    @Select("SELECT * FROM fe_wf_step_operation_config WHERE step_id = #{stepId} AND is_enabled = 1 AND (del_flag = 0 OR del_flag IS NULL) ORDER BY sort_order ASC")
    List<StepOperationConfigPO> selectEnabledByStepId(@Param("stepId") String stepId);

    /**
     * 逻辑删除操作配置
     */
    @Update("UPDATE fe_wf_step_operation_config SET del_flag = 1, update_time = NOW() WHERE config_id = #{configId}")
    int deleteByConfigId(@Param("configId") Long configId);

    /**
     * 根据步骤ID批量逻辑删除
     */
    @Update("UPDATE fe_wf_step_operation_config SET del_flag = 1, update_time = NOW() WHERE step_id = #{stepId}")
    int deleteByStepId(@Param("stepId") String stepId);

    /**
     * 根据定义ID和步骤ID批量逻辑删除
     */
    @Update("UPDATE fe_wf_step_operation_config SET del_flag = 1, update_time = NOW() WHERE definition_id = #{definitionId} AND step_id = #{stepId}")
    int deleteByDefinitionIdAndStepId(@Param("definitionId") String definitionId, @Param("stepId") String stepId);

    /**
     * 批量插入操作配置
     */
    @Insert("<script>" +
            "INSERT INTO fe_wf_step_operation_config (config_id, step_id, definition_id, proc_id, operation_type, operation_code, operation_name, is_enabled, permission_type, permission_value, config_params, sort_order, create_by, create_time, update_by, update_time, del_flag, remark) VALUES " +
            "<foreach collection='list' item='item' separator=','>" +
            "(#{item.configId}, #{item.stepId}, #{item.definitionId}, #{item.procId}, #{item.operationType}, #{item.operationCode}, #{item.operationName}, #{item.isEnabled}, #{item.permissionType}, #{item.permissionValue}, #{item.configParams}, #{item.sortOrder}, #{item.createBy}, #{item.createTime}, #{item.updateBy}, #{item.updateTime}, #{item.delFlag}, #{item.remark})" +
            "</foreach>" +
            "</script>")
    @Options(useGeneratedKeys = false)
    int batchInsert(@Param("list") List<StepOperationConfigPO> list);
}
