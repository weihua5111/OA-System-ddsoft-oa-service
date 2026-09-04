package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.StepInstance;
import java.util.List;
import java.util.Optional;

/**
 * 步骤实例仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义步骤实例的数据访问接口
 */
public interface StepInstanceRepository {

    /**
     * 保存步骤实例
     */
    StepInstance save(StepInstance stepInstance);

    /**
     * 更新步骤实例
     */
    StepInstance update(StepInstance stepInstance);

    /**
     * 根据ID查找步骤实例
     */
    Optional<StepInstance> findById(String id);

    /**
     * 根据流程实例ID查找步骤实例列表
     */
    List<StepInstance> findByProcessInstanceId(String processInstanceId);

    /**
     * 根据办理人查找步骤实例
     */
    List<StepInstance> findByAssignee(String assignee);

    /**
     * 根据流程实例ID和状态查找步骤实例
     */
    List<StepInstance> findByProcessInstanceIdAndStatus(String processInstanceId, String status);

    /**
     * 删除步骤实例
     */
    void delete(String id);

    /**
     * 根据流程实例ID删除所有步骤实例
     */
    void deleteByProcessInstanceId(String processInstanceId);
}
