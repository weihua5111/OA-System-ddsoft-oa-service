package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 资产回收项状态（契约 05 卷 §5.8 专项族 exit，字典 recovery_status）。
 * 20261116-chenweihua：真源 demo/exit.ts RecoveryStatus / recoveryStatusLabel / isRecoverySettled。
 * pending 待回收 → processing 回收中 → recovered 已回收；pending/processing 可 written_off 已核销。
 * 结清口径 = recovered | written_off（完成退出门禁要求回收项全部结清）。
 */
@Getter
public enum PartnerRecoveryStatusEnum {

    PENDING("pending", "待回收"),
    PROCESSING("processing", "回收中"),
    RECOVERED("recovered", "已回收"),
    WRITTEN_OFF("written_off", "已核销");

    private final String code;
    private final String label;

    PartnerRecoveryStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerRecoveryStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerRecoveryStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    /** 中文显示名；非法 code 原样返回 */
    public static String labelOf(String code) {
        PartnerRecoveryStatusEnum item = of(code);
        return item == null ? code : item.label;
    }

    /** 已结清（demo isRecoverySettled）：recovered | written_off */
    public boolean isSettled() {
        return this == RECOVERED || this == WRITTEN_OFF;
    }
}