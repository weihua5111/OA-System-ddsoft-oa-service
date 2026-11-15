package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 准入申请状态（契约 01 卷 §1.5 admission_status）。
 * 20261115-chenweihua：admission.status 取值收敛到此枚举；只有 submitted 可审核。
 */
@Getter
public enum PartnerAdmissionStatusEnum {

    DRAFT("draft", "草稿"),
    SUBMITTED("submitted", "已提交"),
    APPROVED("approved", "已通过"),
    REJECTED("rejected", "已驳回"),
    CANCELLED("cancelled", "已取消");

    private final String code;
    private final String label;

    PartnerAdmissionStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerAdmissionStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerAdmissionStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }
}
