package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.TimingSubmitRule;

import java.util.List;
import java.util.Optional;

/**
 * 定时提交规则仓储接口（DDD 端口）
 * 封装 fe_wf_timing_submit_rule 表操作
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
public interface TimingSubmitRuleRepository {

    /**
     * 按 definition_id 查询单条未删除记录
     */
    Optional<TimingSubmitRule> findByDefinitionId(String definitionId);

    /**
     * 按 model_key（或 model.id 字符串）查询所有定时规则
     */
    List<TimingSubmitRule> findByModelKey(String modelKeyOrModelId);

    /**
     * 保存（新增），回填主键
     */
    TimingSubmitRule save(TimingSubmitRule rule);

    /**
     * 按主键更新
     */
    int update(TimingSubmitRule rule);

    /**
     * 按 definition_id 逻辑删除
     */
    int deleteByDefinitionId(String definitionId);

    /**
     * 查询所有已启用的定时规则
     */
    List<TimingSubmitRule> findAllEnabled();
}
