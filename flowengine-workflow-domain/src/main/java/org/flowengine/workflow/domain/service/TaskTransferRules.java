package org.flowengine.workflow.domain.service;

import java.util.LinkedHashSet;
import java.util.List;

/**
 * 监控转交纯规则：入参校验与「主办+经办」组合的排序去重。
 *
 * <p>20261212-chenweihua：自 TaskForwardService.transferInstStepUsers 原样搬入。
 * 主办在前、经办在后；LinkedHashSet 去重且保序（主办同时被选为经办时只保留主办身份），
 * 该顺序直接决定重建待办行的 user_type/sort_no，不可改为无序集合。
 */
public final class TaskTransferRules {

    private TaskTransferRules() {
    }

    /**
     * 校验实例/步骤/主办人并产出保序去重的办理人组合（首位恒为主办）。
     */
    public static LinkedHashSet<String> resolveHandlers(String instId, String stepId,
                                                        String hostUserId, List<String> handlerUserIds) {
        if (instId == null || instId.isBlank() || stepId == null || stepId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID或步骤ID为空");
        }
        if (hostUserId == null || hostUserId.isBlank()) {
            throw new WorkflowBusinessException("主办人不能为空");
        }
        LinkedHashSet<String> handlers = new LinkedHashSet<>();
        handlers.add(hostUserId);
        if (handlerUserIds != null) {
            for (String id : handlerUserIds) {
                if (id != null && !id.isBlank()) {
                    handlers.add(id);
                }
            }
        }
        return handlers;
    }
}