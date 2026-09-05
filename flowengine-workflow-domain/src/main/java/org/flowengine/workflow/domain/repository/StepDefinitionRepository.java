package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.StepDefinition;

import java.util.List;
import java.util.Optional;

/**
 * 步骤定义仓储接口（DDD 端口）
 * 封装 fe_wf_step_definition 表查询操作
 *
 * @author 陈伟华
 * @date 2026-09-04
 * @update 2026-09-05 扩展方法以支持步骤配置模块
 */
public interface StepDefinitionRepository {

    /**
     * 按 model_key 查询所有未删除步骤定义
     */
    List<StepDefinition> findByModelKey(String modelKey);

    /**
     * 根据步骤ID查询步骤定义
     */
    Optional<StepDefinition> findByStepId(String stepId);

    /**
     * 根据流程定义ID查询所有步骤
     */
    List<StepDefinition> findByDefinitionId(String definitionId);

    /**
     * 根据流程定义Key查询所有步骤
     */
    List<StepDefinition> findByDefinitionKey(String definitionKey);

    /**
     * 保存步骤定义
     */
    StepDefinition save(StepDefinition stepDefinition);

    /**
     * 更新步骤定义
     */
    StepDefinition update(StepDefinition stepDefinition);

    /**
     * 删除步骤定义
     */
    void delete(String stepId);

    /**
     * 根据流程定义ID删除所有步骤定义
     */
    void deleteByDefinitionId(String definitionId);
}
