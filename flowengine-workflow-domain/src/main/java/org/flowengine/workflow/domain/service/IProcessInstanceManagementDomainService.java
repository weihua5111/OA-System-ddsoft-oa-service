package org.flowengine.workflow.domain.service;

import java.util.List;
import java.util.Map;

/**
 * 流程实例管理领域服务接口
 * 定义流程实例生命周期管理的核心业务操作
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface IProcessInstanceManagementDomainService {

    /**
     * 流程实例状态常量
     */
    int STATUS_APPLY = 1;
    int STATUS_RUNNING = 2;
    int STATUS_COMPLETED = 3;
    int STATUS_WITHDRAWN = 0;
    int STATUS_TERMINATED = 9;

    /**
     * 删除状态常量
     */
    int DELETE_STATUS_NORMAL = 0;
    int DELETE_STATUS_DELETED = 1;
    int DELETE_STATUS_LOGIC = 2;

    /**
     * 验证结果
     */
    record ValidationResult(boolean valid, String message) {}

    /**
     * 执行物理删除流程实例
     *
     * @param instId 流程实例ID
     * @return 是否删除成功
     */
    boolean executePhysicalDeletion(String instId);

    /**
     * 执行逻辑删除流程实例
     *
     * @param instId 流程实例ID
     * @param deleteStatus 删除状态值
     * @return 是否删除成功
     */
    boolean executeLogicalDeletion(String instId, int deleteStatus);

    /**
     * 恢复已删除的流程实例
     *
     * @param instId 流程实例ID
     * @return 是否恢复成功
     */
    boolean executeRestoration(String instId);

    /**
     * 终止流程实例
     *
     * @param instId 流程实例ID
     * @param reason 终止原因
     * @return 是否终止成功
     */
    boolean executeTermination(String instId, String reason);

    /**
     * 更新流程实例工作名称
     *
     * @param instId 流程实例ID
     * @param workName 新的工作名称
     * @return 是否更新成功
     */
    boolean updateWorkName(String instId, String workName);

    /**
     * 获取流程实例Profile概要信息
     *
     * @param procId 流程定义ID
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @param taskId 任务ID
     * @return Profile信息Map
     */
    Map<String, Object> getProfileSummary(String procId, String instId, String stepId, String taskId);

    /**
     * 验证流程实例是否可以执行指定操作
     *
     * @param instId 流程实例ID
     * @param requiredStatus 所需的状态
     * @return 验证结果
     */
    ValidationResult validateOperation(String instId, int... requiredStatus);

    /**
     * 获取我的相关实例列表
     *
     * @param userId 用户ID
     * @param keyword 关键字搜索
     * @param relateType 关联类型
     * @param page 页码
     * @param size 每页数量
     * @return 相关实例ID列表
     */
    List<String> getMyRelatedInstanceIds(String userId, String keyword, String relateType, int page, int size);

    // ==================== 挂起/恢复功能 ====================

    /**
     * 挂起状态常量
     */
    int HOLD_UP_STATUS_NORMAL = 0;
    int HOLD_UP_STATUS_SUSPENDED = 1;

    /**
     * 挂起结果
     */
    record SuspendResult(boolean success, String message, java.time.LocalDateTime suspendTime) {}

    /**
     * 挂起状态信息
     */
    record SuspendStatus(
            boolean isSuspended,
            Long suspendUserId,
            String suspendUserName,
            java.time.LocalDateTime suspendTime,
            String suspendReason,
            boolean canActivate
    ) {}

    /**
     * 挂起流程实例
     *
     * @param instId 流程实例ID
     * @param userId 挂起用户ID
     * @param userName 挂起用户名称
     * @param reason 挂起原因
     * @return 挂起结果
     */
    SuspendResult suspendProcessInstance(String instId, Long userId, String userName, String reason);

    /**
     * 恢复流程实例
     *
     * @param instId 流程实例ID
     * @param userId 恢复用户ID
     * @param userName 恢复用户名称
     * @param reason 恢复原因
     * @return 是否恢复成功
     */
    boolean activateProcessInstance(String instId, Long userId, String userName, String reason);

    /**
     * 获取挂起状态
     *
     * @param instId 流程实例ID
     * @return 挂起状态信息
     */
    SuspendStatus getSuspendStatus(String instId);

    /**
     * 验证挂起权限
     *
     * @param instId 流程实例ID
     * @param userId 用户ID
     * @return 验证结果
     */
    ValidationResult validateSuspendPermission(String instId, Long userId);

    /**
     * 验证恢复权限
     *
     * @param instId 流程实例ID
     * @param userId 用户ID
     * @return 验证结果
     */
    ValidationResult validateActivatePermission(String instId, Long userId);
}
