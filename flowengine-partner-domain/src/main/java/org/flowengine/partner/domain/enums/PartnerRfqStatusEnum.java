package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 询价单状态（契约 02 卷 §2.2，真源 demo/sourcing.ts RfqStatus）。
 *
 * <p>20261115-chenweihua：02 卷分卷 §2.6 曾列 draft/quoting/comparing/awarded/closed/cancelled，
 * 与前端 demo 真源不一致；按 README「字段以附录 A 为准」（附录由 demo 生成）裁决，
 * 取值收敛到 demo：draft/quoting/evaluating/awarded/cancelled/expired。
 */
@Getter
public enum PartnerRfqStatusEnum {

    DRAFT("draft", "草稿"),
    QUOTING("quoting", "报价中"),
    EVALUATING("evaluating", "定标中"),
    AWARDED("awarded", "已定标"),
    CANCELLED("cancelled", "已取消"),
    EXPIRED("expired", "已过期");

    private final String code;
    private final String label;

    PartnerRfqStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerRfqStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerRfqStatusEnum item : values()) {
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