package org.flowengine.workflow.infrastructure.workflow.mapper.step;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.step.StepDefinitionPO;

import java.util.List;

/**
 * 流程步骤定义Mapper接口
 * <p>
 * 修复历史：本文件原本只有接口声明，所有自定义方法依赖同名 xml 实现，但该 xml 不存在，
 * 导致运行时 Invalid bound statement 异常。这里把核心方法改成 MyBatis 注解 SQL，
 * 彻底脱离对 xml 的依赖。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface StepDefinitionMapper extends BaseMapper<StepDefinitionPO> {

    /**
     * 根据流程定义ID查询步骤列表
     */
    @Select("SELECT * FROM fe_wf_step_definition WHERE definition_id = #{definitionId} AND (del_flag = 0 OR del_flag IS NULL)")
    List<StepDefinitionPO> selectByDefinitionId(@Param("definitionId") String definitionId);

    /**
     * 根据流程ID查询步骤列表（兼容 proc_id 字段）
     */
    @Select("SELECT * FROM fe_wf_step_definition WHERE definition_id = #{procId} AND (del_flag = 0 OR del_flag IS NULL)")
    List<StepDefinitionPO> selectByProcId(@Param("procId") String procId);

    /**
     * 根据步骤ID查询步骤定义
     */
    @Select("SELECT * FROM fe_wf_step_definition WHERE step_id = #{stepId} AND (del_flag = 0 OR del_flag IS NULL) LIMIT 1")
    StepDefinitionPO selectByStepId(@Param("stepId") String stepId);

    /**
     * 根据流程定义ID和步骤Key查询步骤
     */
    @Select("SELECT * FROM fe_wf_step_definition WHERE definition_id = #{definitionId} AND step_key = #{stepKey} AND (del_flag = 0 OR del_flag IS NULL) LIMIT 1")
    StepDefinitionPO selectByDefinitionIdAndStepKey(
            @Param("definitionId") String definitionId,
            @Param("stepKey") String stepKey);

    /**
     * 根据主键ID查询步骤定义
     */
    @Select("SELECT * FROM fe_wf_step_definition WHERE id = #{id} AND (del_flag = 0 OR del_flag IS NULL) LIMIT 1")
    StepDefinitionPO selectById(@Param("id") Long id);

    /**
     * 批量插入步骤定义
     */
    int batchInsert(@Param("list") List<StepDefinitionPO> list);

    /**
     * 更新排序顺序
     */
    @Update("UPDATE fe_wf_step_definition SET step_order = #{stepOrder} WHERE id = #{id}")
    int updateSortOrder(
            @Param("id") Long id,
            @Param("sortOrder") Integer sortOrder,
            @Param("stepOrder") Integer stepOrder,
            @Param("updateBy") String updateBy);

    /**
     * 根据流程定义ID删除步骤（软删除）
     */
    @Update("UPDATE fe_wf_step_definition SET del_flag = 1, update_by = #{updateBy} WHERE definition_id = #{definitionId}")
    int deleteByDefinitionId(@Param("definitionId") String definitionId, @Param("updateBy") String updateBy);

    /**
     * 根据流程ID删除步骤（软删除）
     */
    @Update("UPDATE fe_wf_step_definition SET del_flag = 1, update_by = #{updateBy} WHERE definition_id = #{procId}")
    int deleteByProcId(@Param("procId") String procId, @Param("updateBy") String updateBy);

    /**
     * 查询流程第一个步骤
     */
    @Select("SELECT * FROM fe_wf_step_definition WHERE definition_id = #{definitionId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY id ASC LIMIT 1")
    StepDefinitionPO selectFirstStep(@Param("definitionId") String definitionId);

    /**
     * 查询流程最后一个步骤
     */
    @Select("SELECT * FROM fe_wf_step_definition WHERE definition_id = #{definitionId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY id DESC LIMIT 1")
    StepDefinitionPO selectLastStep(@Param("definitionId") String definitionId);

    /**
     * 统计步骤数量
     */
    @Select("SELECT COUNT(*) FROM fe_wf_step_definition WHERE definition_id = #{definitionId} AND (del_flag = 0 OR del_flag IS NULL)")
    int countByDefinitionId(@Param("definitionId") String definitionId);

    /**
     * 判断步骤Key是否存在（修复：原本依赖不存在的 xml）
     */
    @Select("SELECT COUNT(*) FROM fe_wf_step_definition WHERE definition_id = #{definitionId} AND step_key = #{stepKey} AND (del_flag = 0 OR del_flag IS NULL) AND (#{excludeId} IS NULL OR id <> #{excludeId})")
    int existsByStepKey(
            @Param("definitionId") String definitionId,
            @Param("stepKey") String stepKey,
            @Param("excludeId") Long excludeId);

    /**
     * 物理删除：根据 definition_id 删除所有步骤定义（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_step_definition WHERE definition_id = #{definitionId}")
    int deletePhysicallyByDefinitionId(@Param("definitionId") String definitionId);
}
