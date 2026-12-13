package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.step.StepOperationConfig;

import java.util.List;

/**
 * 步骤操作配置仓储端口（AD-002 第十二批）。
 * <p>
 * 等价替换 StepOperationConfigApplicationServiceImpl 对 StepOperationConfigMapper 的直连，
 * 方法集为调用点实际消费的七条自定义 SQL 的最小覆盖，Wrapper/SQL 形状全部留在适配器。
 * 与 {@code fe_wf_step_setting_legacy} 的 StepSettingRepository 刻意分立（不同表、不同语义）。
 */
public interface StepOperationConfigRepository {

    /**
     * 按定义+步骤查询配置行（自定义 SQL 原样转发，未删除、组内按 sort_order 升序）。
     */
    List<StepOperationConfig> findByDefinitionIdAndStepId(String definitionId, String stepId);

    /**
     * 按流程定义查询全部配置行（自定义 SQL 原样转发）。
     */
    List<StepOperationConfig> findByDefinitionId(String definitionId);

    /**
     * 按流程定义批量查询（自定义 SQL 原样转发，IN 列表由调用方分批控制）。
     */
    List<StepOperationConfig> findByDefinitionIds(List<String> definitionIds);

    /**
     * 按步骤查询配置行（自定义 SQL 原样转发）。
     */
    List<StepOperationConfig> findByStepId(String stepId);

    /**
     * 按步骤查询启用中的配置行（自定义 SQL 原样转发）。
     */
    List<StepOperationConfig> findEnabledByStepId(String stepId);

    /**
     * 按定义+步骤删除（自定义 SQL 原样转发，返回影响行数）。
     */
    int deleteByDefinitionIdAndStepId(String definitionId, String stepId);

    /**
     * 批量插入配置行（batchInsert 自定义 SQL 原样转发，字段集由调用方组装、端口不加工）。
     */
    int batchInsert(List<StepOperationConfig> configs);
}
