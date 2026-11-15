package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 请购单状态（契约 02 卷 §2.1 通用资源 requisition，真源 demo/srm-schema.ts reqStatus）。
 * 草稿 → 已审批 → 已寻源（reqWf：draft→approved→sourced）。
 */
@Getter
public enum PartnerRequisitionStatusEnum {

    DRAFT("draft", "草稿"),
    APPROVED("approved", "已审批"),
    SOURCED("sourced", "已寻源");

    private final String code;
    private final String label;

    PartnerRequisitionStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerRequisitionStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerRequisitionStatusEnum item : values()) {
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
        PartnerRequisitionStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}