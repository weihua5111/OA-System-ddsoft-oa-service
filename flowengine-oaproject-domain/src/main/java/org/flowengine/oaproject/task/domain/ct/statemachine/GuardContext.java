package org.flowengine.oaproject.task.domain.ct.statemachine;

import java.util.Map;
import java.util.Set;

/**
 * 20261116-chenweihua：流转守卫上下文（ct 重构 T0-04）
 * 全部由服务端装配：操作人角色来自权限服务，字段值来自任务实体，
 * 验收/进展评价结论来自对应领域查询——客户端不可直接提供。
 */
public record GuardContext(
        Long operatorId,
        Set<String> operatorRoles,
        Map<String, Object> fieldValues,
        boolean acceptancePassed,
        boolean progressReviewed) {

    public static GuardContext of(Long operatorId, Set<String> roles) {
        return new GuardContext(operatorId, roles, Map.of(), false, false);
    }
}