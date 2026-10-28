package org.flowengine.crm.domain.enums;

import java.util.Arrays;
import java.util.List;

/**
 * CRM 工单状态机。
 * 20261026-chenweihua：状态机写在枚举上而不是散落在服务层的 if 里，
 * 否则「哪些流转合法」这件事会在完结接口、退回接口、编辑接口三处各写一遍，
 * 必然出现两处口径不一致，线上表现为「明明能完结却提示状态不允许」。
 *
 * <p>规则：pending → finished / returned；returned 只能退回 pending 重新提交，
 * <b>不能直接流转到 finished</b> —— 被退回的工单说明处理过程有问题，
 * 补齐资料后必须重新进入待处理队列再完结，否则「退回」这个动作就形同虚设。
 * finished 是终态。
 */
public enum WorkOrderStatusEnum {

    /** 待处理 */
    PENDING("pending", "待处理"),
    /** 被退回 */
    RETURNED("returned", "被退回"),
    /** 已完结 */
    FINISHED("finished", "已完结");

    private final String code;
    private final String label;

    WorkOrderStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static WorkOrderStatusEnum ofCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }

    /**
     * 判断能否流转到目标状态。
     * 20261026-chenweihua：非法流转一律拒绝，不做「静默纠正」，
     * 否则调用方会以为自己改成功了，实际库里还是旧状态，问题被推迟到更晚才暴露。
     */
    public boolean canTransitionTo(WorkOrderStatusEnum target) {
        if (target == null || target == this) {
            return false;
        }
        return allowedTargets().contains(target);
    }

    /** 当前状态允许流转到的目标状态集合 */
    public List<WorkOrderStatusEnum> allowedTargets() {
        return switch (this) {
            case PENDING -> List.of(FINISHED, RETURNED);
            case RETURNED -> List.of(PENDING);
            case FINISHED -> List.of();
        };
    }

    /** 是否终态：终态不再允许任何流转 */
    public boolean isFinal() {
        return allowedTargets().isEmpty();
    }
}
