package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 渠道订单结清状态（契约 03 卷附录 A.100.5 ChannelOrder.settleStatus）。
 * 20261116-chenweihua：open＝未结清（占用额度）；settled＝已结清（释放额度）。
 * 额度占用口径只认 open，结清即释放（demo occupancyOf 真源）。
 */
@Getter
public enum PartnerSettleStatusEnum {

    OPEN("open", "未结清"),
    SETTLED("settled", "已结清");

    private final String code;
    private final String label;

    PartnerSettleStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerSettleStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerSettleStatusEnum item : values()) {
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