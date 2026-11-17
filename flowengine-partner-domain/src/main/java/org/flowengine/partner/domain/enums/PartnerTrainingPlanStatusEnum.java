package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 培训计划状态（契约 05 卷 §5.5 / 附录 A.100.12，training.ts TrainingPlanStatus）。
 * 20261116-chenweihua：planned 待启动 → in_progress 进行中 → completed 已完成 / cancelled 已取消。
 * 与桥接培训快照 FePartnerTraining 是两套形状，不复用。
 */
@Getter
public enum PartnerTrainingPlanStatusEnum {

    PLANNED("planned", "待启动"),
    IN_PROGRESS("in_progress", "进行中"),
    COMPLETED("completed", "已完成"),
    CANCELLED("cancelled", "已取消");

    private final String code;
    private final String label;

    PartnerTrainingPlanStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerTrainingPlanStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerTrainingPlanStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    public static String labelOf(String code) {
        PartnerTrainingPlanStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}