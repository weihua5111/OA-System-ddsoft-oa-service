package org.flowengine.workflow.domain.service;

import org.flowengine.workflow.domain.model.user.UserIds;

import java.util.List;

/**
 * 委托场景纯规则：双方校验、待办归属判定、实例终态守卫、批量上限与转交意见拼接。
 *
 * <p>20261212-chenweihua：自 TaskExecutionService.delegateTask 与
 * BatchDelegateTaskApplicationService 原样搬入；异常顺序与文案逐字保留。
 * 待办比对按 {@link UserIds#normalize} 去租户前缀，与登录态解析同一口径。
 */
public final class TaskDelegationRules {

    /** 单次批量上限，防止无界并行打满线程池 */
    public static final int MAX_BATCH_SIZE = 50;

    private TaskDelegationRules() {
    }

    /**
     * 委托双方校验（入参须已归一化）：操作人可识别 → 受托人已选择 → 不能是自己。
     */
    public static void requireParties(String operatorId, String targetId) {
        if (operatorId == null || operatorId.isBlank()) {
            throw new WorkflowBusinessException("无法识别当前操作人，禁止委托");
        }
        if (targetId == null || targetId.isBlank()) {
            throw new WorkflowBusinessException("请选择委托人");
        }
        if (targetId.equals(operatorId)) {
            throw new WorkflowBusinessException("不能委托给自己");
        }
    }

    /**
     * 用户是否在本步骤待办行中：行内 userId 可能带租户前缀，归一化后比对。
     * 委托严格以业务表未办行为准，不允许 assignee / 临时会签兜底。
     */
    public static boolean containsPendingHandler(List<String> pendingUserIds, String userId) {
        return pendingUserIds != null && pendingUserIds.stream()
                .anyMatch(r -> userId.equals(UserIds.normalize(r)));
    }

    /**
     * 流程必须仍在进行中：已完成(3)/已退回(9)/已作废(99)的实例不再有可委托的待办；
     * 状态为 null 时放行（沿用既有口径，查不到实例不拦）。
     */
    public static void requireInstanceActive(Integer instStatus) {
        if (instStatus != null && (instStatus == 3 || instStatus == 9 || instStatus == 99)) {
            throw new WorkflowBusinessException("流程已结束，无法委托");
        }
    }

    /** 批量转交条数校验：空批量与超上限分别拒绝，文案带上限与实际条数。 */
    public static void requireBatchSize(int count) {
        if (count == 0) {
            throw new WorkflowBusinessException("批量转交请求不能为空");
        }
        if (count > MAX_BATCH_SIZE) {
            throw new WorkflowBusinessException(
                    "单次批量转交最多 " + MAX_BATCH_SIZE + " 条，当前 " + count + " 条");
        }
    }

    /** 转交意见文案：原因空白不拼段；操作人仅 null 不拼段（空串仍拼，沿用既有口径）。 */
    public static String opinionContent(String targetUserId, String reason, String operatorId) {
        StringBuilder content = new StringBuilder();
        content.append("任务转交给: ").append(targetUserId);
        if (reason != null && !reason.isBlank()) {
            content.append("，原因: ").append(reason);
        }
        if (operatorId != null) {
            content.append("，操作人: ").append(operatorId);
        }
        return content.toString();
    }
}