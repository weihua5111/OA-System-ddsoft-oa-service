package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitRulePO;

import java.util.List;

/**
 * 定时提交规则配置 Mapper
 * 用于查询和管理流程模型的定时提交规则配置
 *
 * @author 陈伟华
 * @since 2026-07-14
 */
@Mapper
public interface TimingSubmitRuleMapper extends BaseMapper<TimingSubmitRulePO> {

    /**
     * 根据流程定义ID查询定时规则配置
     *
     * @param definitionId 流程定义ID
     * @return 定时规则配置
     */
    @Select("SELECT * FROM fe_wf_timing_submit_rule " +
            "WHERE definition_id = #{definitionId} " +
            "AND del_flag = 0")
    TimingSubmitRulePO selectByDefinitionId(@Param("definitionId") String definitionId);

    /**
     * 查询所有已启用的定时规则配置
     * 用于调度器扫描可执行的定时规则
     *
     * @return 已启用的定时规则配置列表
     */
    @Select("SELECT * FROM fe_wf_timing_submit_rule " +
            "WHERE enabled = 1 " +
            "AND del_flag = 0")
    List<TimingSubmitRulePO> selectAllEnabled();

    /**
     * 根据流程定义ID删除配置（逻辑删除）
     *
     * @param definitionId 流程定义ID
     * @return 删除的行数
     */
    @Update("UPDATE fe_wf_timing_submit_rule " +
            "SET del_flag = 1, update_time = CURRENT_TIMESTAMP " +
            "WHERE definition_id = #{definitionId} AND del_flag = 0")
    int deleteByDefinitionId(@Param("definitionId") String definitionId);

    // ==================== 20260724 新增（ADR-0010 流程定义版本化快照）====================

    /**
     * 按 model_key（兼容 fe_wf_model.id 字符串形式）查询定时规则。
     * <p>fe_wf_timing_submit_rule.definition_id 实际存的是 model_key 或 model.id。
     *      为兼容两种用法，这里直接按字符串匹配。
     *
     * @param modelKeyOrModelId 流程模型 key 或 model.id（字符串形式）
     * @return 该流程下所有定时规则（通常 0-1 条）
     */
    @Select("SELECT * FROM fe_wf_timing_submit_rule " +
            "WHERE definition_id = #{modelKeyOrModelId} " +
            "  AND del_flag = 0 " +
            "ORDER BY id ASC")
    List<TimingSubmitRulePO> selectByModelKey(@Param("modelKeyOrModelId") String modelKeyOrModelId);
}
