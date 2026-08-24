package org.flowengine.workflow.domain.service;

/**
 * 流程退回领域服务接口
 * 定义流程退回核心业务操作
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface IProcessRejectDomainService {

    /**
     * 退回类型常量
     */
    int BACK_TYPE_TO_STARTER = 1;
    int BACK_TYPE_TO_PREV = 2;
    int BACK_TYPE_TO_STEP = 3;

    /**
     * 退回结果记录
     *
     * @param success 是否成功
     * @param backType 退回类型
     * @param fromStepId 退回来源步骤ID
     * @param fromStepName 退回来源步骤名称
     * @param toStepId 退回目标步骤ID
     * @param toStepName 退回目标步骤名称
     * @param toUserId 退回目标用户ID
     * @param toUserName 退回目标用户名称
     * @param taskId 新创建的任务ID
     * @param message 消息
     */
    record BackResult(
        boolean success,
        int backType,
        String fromStepId,
        String fromStepName,
        String toStepId,
        String toStepName,
        String toUserId,
        String toUserName,
        String taskId,
        String message
    ) {}

    /**
     * 退回验证结果
     *
     * @param valid 是否有效
     * @param message 消息
     */
    record BackValidationResult(boolean valid, String message) {}

    /**
     * 退回给发起人
     *
     * @param instId 流程实例ID
     * @param stepId 当前步骤ID
     * @param userId 当前用户ID
     * @param userName 当前用户名称
     * @param opinion 退回意见
     * @return 退回结果
     */
    BackResult rejectToStarter(String instId, String stepId, String userId, String userName, String opinion);

    /**
     * 退回给上一步审批人
     *
     * @param instId 流程实例ID
     * @param stepId 当前步骤ID
     * @param userId 当前用户ID
     * @param userName 当前用户名称
     * @param opinion 退回意见
     * @return 退回结果
     */
    BackResult rejectToPrevStep(String instId, String stepId, String userId, String userName, String opinion);

    /**
     * 退回给指定步骤
     *
     * @param instId 流程实例ID
     * @param stepId 当前步骤ID
     * @param targetStepId 目标步骤ID
     * @param userId 当前用户ID
     * @param userName 当前用户名称
     * @param opinion 退回意见
     * @return 退回结果
     */
    BackResult rejectToStep(String instId, String stepId, String targetStepId, String userId, String userName, String opinion);

    /**
     * 验证退回权限
     *
     * @param instId 流程实例ID
     * @param stepId 当前步骤ID
     * @param userId 当前用户ID
     * @return 验证结果
     */
    BackValidationResult validateBackPermission(String instId, String stepId, String userId);

    /**
     * 获取可退回的步骤列表
     *
     * @param instId 流程实例ID
     * @param stepId 当前步骤ID
     * @return 可退回步骤信息列表
     */
    java.util.List<BackableStep> getBackableSteps(String instId, String stepId);

    /**
     * 可退回步骤信息
     *
     * @param stepId 步骤ID
     * @param stepName 步骤名称
     * @param userId 审批人ID
     * @param userName 审批人名称
     * @param backTime 审批时间
     * @param stepOrder 步骤顺序
     */
    record BackableStep(
        String stepId,
        String stepName,
        String userId,
        String userName,
        java.time.LocalDateTime backTime,
        Integer stepOrder
    ) {}
}
