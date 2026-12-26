package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.enums.RiskStatus;
import org.flowengine.common.core.exception.ServiceException;

import java.util.Map;
import java.util.Set;

/**
 * 风险状态机守卫：DRAFT → ASSESSED → ACTIVE → CLOSED；DRAFT/ASSESSED 可 CANCELLED；终态不可回退。
 */
public final class RiskStateRule {

    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            RiskStatus.DRAFT.getCode(), Set.of(RiskStatus.ASSESSED.getCode(), RiskStatus.CANCELLED.getCode()),
            RiskStatus.ASSESSED.getCode(), Set.of(RiskStatus.ACTIVE.getCode(), RiskStatus.DRAFT.getCode(), RiskStatus.CANCELLED.getCode()),
            RiskStatus.ACTIVE.getCode(), Set.of(RiskStatus.CLOSED.getCode()),
            RiskStatus.CLOSED.getCode(), Set.of(),
            RiskStatus.CANCELLED.getCode(), Set.of()
    );

    private RiskStateRule() {
    }

    public static boolean canTransit(String from, String to) {
        Set<String> next = TRANSITIONS.get(from);
        return next != null && next.contains(to);
    }

    public static void assertTransit(String from, String to) {
        if (RiskStatus.fromCode(to) == null) {
            throw new ServiceException("AUD-RISK-400 非法风险状态：" + to, 400);
        }
        if (!canTransit(from, to)) {
            throw new ServiceException("AUD-RISK-409 风险状态不允许从 " + from + " 流转到 " + to, 409);
        }
    }

    public static boolean isFinal(String status) {
        return RiskStatus.CLOSED.getCode().equals(status) || RiskStatus.CANCELLED.getCode().equals(status);
    }
}