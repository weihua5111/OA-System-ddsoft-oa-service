package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.StepDefinition;

import java.util.List;
import java.util.Optional;

/**
 * 步骤定义仓储接口（DDD 端口）
 * 封装 fe_wf_step_definition 表查询操作
 *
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
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 按流程定义 ID 物理删除步骤定义（自定义 SQL 原样转发，供模型彻底删除级联）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code stepDefinitionMapper.deletePhysicallyByDefinitionId} 直连。
     * <b>与 {@link #deleteByDefinitionId}（Wrapper 逻辑删除）刻意不同</b>，不可互换。
     */
    int deletePhysicallyByDefinitionId(String definitionId);
}
