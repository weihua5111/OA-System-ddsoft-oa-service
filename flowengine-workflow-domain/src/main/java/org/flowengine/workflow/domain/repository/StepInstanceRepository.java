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

    /**
     * 更新「当前办理人」（fe_wf_inst_step.deal_user，仅未办且未软删的步骤行）。
     *
     * <p>AD-002 第一批（TaskSignService 注入端口化）新增：加签/临时经办人要同步
     * 列表「当前办理人」列，口径逐字沿用 {@code InstStepMapper#updatePendingCurhandler}：
     * WHERE inst_id + step_id + deal_time IS NULL + del_flag 正常。
     * deal_user 存逗号分隔的用户ID，拼接口径由调用方负责，本端口原样落库。
     *
     * @param instId   流程实例ID
     * @param stepId   步骤ID
     * @param dealUser 当前办理人（逗号分隔的用户ID）
     * @return 影响行数
     */
    int updatePendingCurhandler(String instId, String stepId, String dealUser);

    /**
     * 把当前步骤的办理时间写入 fe_wf_inst_step（deal_time + deal_user）。
     *
     * <p>AD-002 第二批（TaskExecutionService 注入端口化）新增：完成任务/步骤跳过
     * 代提交后标记当前步骤已流转，口径逐字沿用 {@code InstStepMapper#updateDealTime}：
     * SET deal_time=CURRENT_TIMESTAMP + deal_user，WHERE inst_id + step_id + deal_time IS NULL。
     * 返回 0 的两种情形（已有 deal_time / 无该步骤记录）由调用方区分处理。
     *
     * @param instId   流程实例ID
     * @param stepId   步骤ID
     * @param dealUser 办理人ID
     * @return 影响行数
     */
    int updateDealTime(String instId, String stepId, String dealUser);
}
