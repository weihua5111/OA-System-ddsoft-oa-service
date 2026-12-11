package org.flowengine.workflow.domain.service;

import org.flowengine.workflow.domain.model.user.StepSignUserRow;
import org.flowengine.workflow.domain.service.IProcessRejectDomainService.BackResult;
import org.flowengine.workflow.domain.service.IProcessRejectDomainService.BackValidationResult;

import java.util.List;
import java.util.function.Supplier;

/**
 * 回退场景纯规则：退回准入判定、rejectType 归一化、类型名映射与日志文案拼接。
 *
 * <p>20261212-chenweihua：判定自 ProcessRejectDomainServiceImpl.validateBackPermission、
 * 文案自 ProcessRejectApplicationService 原样搬入；异常/失败文案逐字保留。
 * 注意退回的待办口径是 dealStatus 严格为 0（null 不算待办），与加签场景刻意不同。
 */
public final class ProcessRejectRules {

    private ProcessRejectRules() {
    }

    /**
     * 退回准入：实例存在 → 状态为进行中(1/2) → 本人在本步骤待办且严格未办。
     * 待办行经 Supplier 延迟取数，前置校验失败不触发查询，保持原访问顺序；
     * 行已按当前步骤过滤（步骤过滤属取数口径，留在仓储侧）。
     * 状态为 null 时沿用既有拆箱 NPE，不做静默放行或拒绝。
     */
    public static BackValidationResult validateBack(boolean instanceExists, Integer instStatus,
                                                    Supplier<List<StepSignUserRow>> stepRows, String userId) {
        if (!instanceExists) {
            return new BackValidationResult(false, "流程实例不存在");
        }
        if (instStatus != 1 && instStatus != 2) {
            return new BackValidationResult(false, "流程状态不允许退回操作");
        }
        boolean isPendingUser = stepRows.get().stream()
                .anyMatch(r -> userId.equals(r.userId()) && Integer.valueOf(0).equals(r.dealStatus()));
        if (!isPendingUser) {
            return new BackValidationResult(false, "当前用户不在待办列表中，无权退回");
        }
        return new BackValidationResult(true, null);
    }

    /** rejectType 归一化：null 按退回上一步，其余统一小写。 */
    public static String resolveRejectType(String rejectType) {
        return rejectType != null ? rejectType.toLowerCase() : "to_prev";
    }

    /** 退回类型码 → 对外英文码，未知回落 unknown。 */
    public static String backTypeName(int backType) {
        return switch (backType) {
            case IProcessRejectDomainService.BACK_TYPE_TO_STARTER -> "to_starter";
            case IProcessRejectDomainService.BACK_TYPE_TO_PREV -> "to_prev";
            case IProcessRejectDomainService.BACK_TYPE_TO_STEP -> "to_step";
            default -> "unknown";
        };
    }

    /** 退回类型码 → 中文名，未知回落「未知退回」。 */
    public static String backTypeNameCN(int backType) {
        return switch (backType) {
            case IProcessRejectDomainService.BACK_TYPE_TO_STARTER -> "退回发起人";
            case IProcessRejectDomainService.BACK_TYPE_TO_PREV -> "退回上一步";
            case IProcessRejectDomainService.BACK_TYPE_TO_STEP -> "退回指定步骤";
            default -> "未知退回";
        };
    }

    /**
     * 退回日志的操作内容（comment 字段）。
     * 可能为 null 的字段用空串兜底，否则拼接会出现「从【null】退至【XXX】」，
     * 前端日志面板会显示生硬的 null 文本。
     */
    public static String rejectLogContent(BackResult result, String opinion) {
        String typeName = backTypeNameCN(result.backType());
        String content = "退回：" + typeName;
        if (result.toStepName() != null) {
            String fromName = result.fromStepName() != null ? result.fromStepName() : "";
            String toName = result.toStepName() != null ? result.toStepName() : "";
            content += "，从【" + fromName + "】退至【" + toName + "】";
        }
        if (result.toUserName() != null) {
            content += "（目标：" + result.toUserName() + "）";
        }
        if (opinion != null && !opinion.isBlank()) {
            content += "，意见：" + opinion;
        }
        return content;
    }
}