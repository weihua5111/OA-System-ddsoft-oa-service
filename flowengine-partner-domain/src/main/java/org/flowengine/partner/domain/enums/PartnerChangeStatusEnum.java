package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 变更申请状态（契约 05 卷 §5.9 专项族 change，字典 change_status）。
 * 20261116-chenweihua：真源 demo/change.ts ChangeStatus / changeStatusLabel。
 * pending 待审批 →（review）approved 已批准·待实施 / rejected 已驳回；approved →（implement）implemented 已实施。
 */
@Getter
public enum PartnerChangeStatusEnum {

    PENDING("pending", "待审批"),
    APPROVED("approved", "已批准·待实施"),
    REJECTED("rejected", "已驳回"),
    IMPLEMENTED("implemented", "已实施");

    private final String code;
    private final String label;

    PartnerChangeStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerChangeStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerChangeStatusEnum item : values()) {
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
        PartnerChangeStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}