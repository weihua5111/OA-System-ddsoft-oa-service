package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 授权状态（契约 03 卷 §3.6 partner_auth_status，真源 demo/authorization.ts AuthStatus）。
 * 20261116-chenweihua：四值含 expired —— 契约 §3.6 只列 active/suspended/terminated，
 * 但 demo resumeAuthorization 在已过有效期时落 expired（附录 A.100.5 引 demo 类型），从 demo 真源。
 */
@Getter
public enum PartnerAuthStatusEnum {

    ACTIVE("active", "生效中"),
    EXPIRED("expired", "已过期"),
    SUSPENDED("suspended", "已暂停"),
    TERMINATED("terminated", "已终止");

    private final String code;
    private final String label;

    PartnerAuthStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerAuthStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerAuthStatusEnum item : values()) {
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