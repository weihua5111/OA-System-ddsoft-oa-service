package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 集成连接状态（契约 05 卷 §5.9 专项族 integration，字典 integration_status）。
 * 20261116-chenweihua：真源 demo/integration.ts IntegrationStatus / integrationStatusLabel。
 * 输出状态由 PartnerIntegrationCalc.judgeStatus 派生（成功率 + 失败次数 + 启用态），种子列仅留痕。
 */
@Getter
public enum PartnerIntegrationStatusEnum {

    CONNECTED("connected", "正常"),
    DEGRADED("degraded", "降级"),
    DISCONNECTED("disconnected", "断开"),
    PAUSED("paused", "已暂停");

    private final String code;
    private final String label;

    PartnerIntegrationStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerIntegrationStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerIntegrationStatusEnum item : values()) {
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
        PartnerIntegrationStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}