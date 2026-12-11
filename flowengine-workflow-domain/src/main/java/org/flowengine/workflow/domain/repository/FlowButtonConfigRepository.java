package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.FlowButtonConfig;

import java.util.List;
import java.util.Optional;

/**
 * 流程按钮配置仓储接口
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 职责：定义流程按钮配置的数据访问接口
 */
public interface FlowButtonConfigRepository {

    /**
     * 根据流程定义ID查询按钮配置列表
     */
    List<FlowButtonConfig> findByDefinitionId(String definitionId);

    /**
     * 根据流程定义ID查询单个按钮配置
     */
    Optional<FlowButtonConfig> findOneByDefinitionId(String definitionId);

    /**
     * 根据步骤ID查询按钮配置列表
     */
    List<FlowButtonConfig> findByStepId(Long stepId);

    /**
     * 根据按钮ID查询按钮配置
     */
    Optional<FlowButtonConfig> findByButtonId(Long buttonId);

    /**
     * 根据流程实例ID查询按钮配置列表
     */
    List<FlowButtonConfig> findByProcId(String procId);

    /**
     * 根据按钮编码查询按钮配置
     */
    Optional<FlowButtonConfig> findByButtonCode(String buttonCode, String definitionId);

    /**
     * 根据按钮类型查询按钮配置列表
     */
    List<FlowButtonConfig> findByButtonType(String buttonType, String definitionId);

    /**
     * 统计流程定义下的按钮数量
     */
    int countByDefinitionId(String definitionId);

    /**
     * 根据流程定义ID查询可见的按钮列表
     */
    List<FlowButtonConfig> findVisibleByDefinitionId(String definitionId);

    /**
     * 保存按钮配置
     */
    FlowButtonConfig save(FlowButtonConfig config);

    /**
     * 更新按钮配置
     */
    FlowButtonConfig update(FlowButtonConfig config);

    /**
     * 删除按钮配置
     */
    void delete(Long id);

    /**
     * 根据流程定义ID删除按钮配置
     */
    void deleteByDefinitionId(String definitionId);
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 按流程定义 ID 物理删除按钮配置（自定义 SQL 原样转发，供模型彻底删除级联）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code flowButtonConfigMapper.deletePhysicallyByDefinitionId} 直连。
     * <b>与 {@link #deleteByDefinitionId}（逻辑删除、补 system 操作人）刻意不同</b>，不可互换。
     */
    int deletePhysicallyByDefinitionId(String definitionId);
}
