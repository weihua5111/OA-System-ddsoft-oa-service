package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 邀请状态（契约 01 卷 §1.5 invitation_status）。
 * 20261115-chenweihua：invitation.status 取值收敛到此枚举；只有 pending 可取消。
 */
@Getter
public enum PartnerInvitationStatusEnum {

    PENDING("pending", "待接受"),
    ACCEPTED("accepted", "已接受"),
    EXPIRED("expired", "已过期"),
    CANCELLED("cancelled", "已取消");

    private final String code;
    private final String label;

    PartnerInvitationStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerInvitationStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerInvitationStatusEnum item : values()) {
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
