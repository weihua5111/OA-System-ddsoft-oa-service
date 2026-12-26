package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.enums.SodConflictStatus;
import org.flowengine.common.core.exception.ServiceException;

import java.time.LocalDate;
import java.util.Set;

/**
 * 职责分离（SoD）规则：R-SOD-001 互斥判定；豁免必须有期限与审批人，规则不允许豁免时不得豁免。
 */
public final class SodRule {

    private SodRule() {
    }

    /** 同一持有人是否同时持有互斥对的两侧岗位/权限。 */
    public static boolean holdsBothSides(Set<String> holder, String sideA, String sideB) {
        if (holder == null || sideA == null || sideB == null) {
            return false;
        }
        return holder.contains(sideA.trim()) && holder.contains(sideB.trim());
    }

    /**
     * 豁免申请校验：规则须允许豁免；豁免期限不能为空、不能早于今天；豁免审批人不能为空。
     * 校验不通过抛出带 AUD-SOD-* 错误码的 ServiceException。
     */
    public static void assertWaive(boolean allowWaive, LocalDate deadline, String approver, LocalDate today) {
        if (!allowWaive) {
            throw new ServiceException("AUD-SOD-409 该规则不允许豁免，须通过岗位分离整改", 409);
        }
        if (deadline == null) {
            throw new ServiceException("AUD-SOD-400 豁免期限不能为空", 400);
        }
        if (approver == null || approver.isBlank()) {
            throw new ServiceException("AUD-SOD-400 豁免审批人不能为空", 400);
        }
        if (deadline.isBefore(today)) {
            throw new ServiceException("AUD-SOD-422 豁免期限已过期，不能补办豁免", 422);
        }
    }

    /** 冲突记录是否允许进入人工处理（OPEN/IGNORED 可处理；已整改/已豁免不可重复处理）。 */
    public static boolean canHandle(String status) {
        return SodConflictStatus.OPEN.getCode().equals(status) || SodConflictStatus.IGNORED.getCode().equals(status);
    }
}
