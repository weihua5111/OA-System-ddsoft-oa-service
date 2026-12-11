package org.flowengine.workflow.domain.service;

import org.flowengine.workflow.domain.model.user.StepSignUserRow;

import java.util.LinkedHashSet;
import java.util.List;

/**
 * 加签场景纯规则：入参校验、当前任务挑选、重复待办判定、排序号与当前办理人推导。
 *
 * <p>20261212-chenweihua：自 TaskSignService.addTempSignUserByInstStep /
 * addPendingTempHandlerRow 原样搬入，不依赖仓储/引擎/登录态；异常顺序与文案逐字保留。
 * 注意本场景「未办」口径是 dealStatus 为 null 或 0（与退回校验的严格 0 刻意不同）。
 */
public final class TaskSignRules {

    private TaskSignRules() {
    }

    /** 按实例/步骤定位待办前的入参校验，实例先于步骤。 */
    public static void requireInstStep(String instId, String stepId) {
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("实例ID不能为空");
        }
        if (stepId == null || stepId.isBlank()) {
            throw new WorkflowBusinessException("步骤ID不能为空");
        }
    }

    /**
     * 挑当前任务：优先第一条未办行（dealStatus null 或 0），全部已办回落首行；
     * 无行或任务ID空白按「任务不存在」拒绝，文案带实例与步骤ID。
     */
    public static String pickCurrentTaskId(List<StepSignUserRow> rows, String instId, String stepId) {
        StepSignUserRow current = rows.stream()
                .filter(item -> item.dealStatus() == null || item.dealStatus() == 0)
                .findFirst()
                .orElse(rows.isEmpty() ? null : rows.get(0));
        if (current == null || current.taskId() == null || current.taskId().isBlank()) {
            throw new WorkflowBusinessException("任务不存在: " + instId + "," + stepId);
        }
        return current.taskId();
    }

    /** 该用户在本步骤是否已有未办行（有则不再插待办，避免同人重复/唯一索引冲突）。 */
    public static boolean hasPendingRow(List<StepSignUserRow> rows, String targetUserId) {
        return rows != null && rows.stream().anyMatch(r -> targetUserId.equals(r.userId())
                && (r.dealStatus() == null || r.dealStatus() == 0));
    }

    /** 新待办行排序号：现有最大 sortNo + 1，null 行忽略，无行从 1 起。 */
    public static int nextSortNo(List<Integer> sortNos) {
        int maxSortNo = 0;
        if (sortNos != null) {
            for (Integer sortNo : sortNos) {
                if (sortNo != null && sortNo > maxSortNo) {
                    maxSortNo = sortNo;
                }
            }
        }
        return maxSortNo + 1;
    }

    /**
     * 「当前办理人」列取值：本步骤全部未办且非空白的用户ID，保序去重，
     * 被加签人恒追加在末位（已在未办行中时不重复）。
     */
    public static LinkedHashSet<String> pendingHandlerIds(List<StepSignUserRow> rows, String targetUserId) {
        LinkedHashSet<String> handlerIds = new LinkedHashSet<>();
        if (rows != null) {
            for (StepSignUserRow row : rows) {
                if ((row.dealStatus() == null || row.dealStatus() == 0)
                        && row.userId() != null && !row.userId().isBlank()) {
                    handlerIds.add(row.userId());
                }
            }
        }
        handlerIds.add(targetUserId);
        return handlerIds;
    }
}