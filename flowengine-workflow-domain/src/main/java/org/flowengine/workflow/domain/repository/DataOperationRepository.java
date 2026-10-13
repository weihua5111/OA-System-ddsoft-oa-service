package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.DataOperation;

import java.util.List;

/**
 * 数据操作配置仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_data_operation 表的读写操作，应用层通过此接口访问数据操作配置，不直接依赖 Mapper/PO。
 * <p>
 * 删除可见性（{@code del_flag = 0 OR del_flag IS NULL}）、启用过滤（{@code is_enabled = TRUE}）
 * 与排序（{@code ORDER BY sort_order, id}）完全由 infrastructure 侧决定，端口不再重复表达。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface DataOperationRepository {

    /**
     * 新增数据操作配置
     *
     * @param dataOperation 数据操作配置
     * @return 新增后的数据操作配置（含 ASSIGN_ID 回填的主键 id）
     */
    DataOperation save(DataOperation dataOperation);

    /**
     * 根据流程定义ID查询数据操作列表
     *
     * @param definitionId 流程定义ID
     * @return 数据操作列表
     */
    List<DataOperation> findByDefinitionId(String definitionId);

    /**
     * 根据流程定义ID和触发时机查询数据操作列表（仅启用）
     *
     * @param definitionId  流程定义ID
     * @param triggerTiming 触发时机
     * @return 数据操作列表
     */
    List<DataOperation> findByDefinitionIdAndTriggerTiming(String definitionId, String triggerTiming);

    /**
     * 根据流程实例ID和触发时机查询数据操作列表（仅启用）
     *
     * @param procId        流程实例ID
     * @param triggerTiming 触发时机
     * @return 数据操作列表
     */
    List<DataOperation> findByProcIdAndTriggerTiming(String procId, String triggerTiming);

    /**
     * 根据步骤ID查询数据操作列表
     *
     * @param stepId 步骤ID
     * @return 数据操作列表
     */
    List<DataOperation> findByStepId(String stepId);

    /**
     * 根据流程定义ID逻辑删除
     *
     * @param definitionId 流程定义ID
     * @return 影响行数
     */
    int deleteByDefinitionId(String definitionId);
}