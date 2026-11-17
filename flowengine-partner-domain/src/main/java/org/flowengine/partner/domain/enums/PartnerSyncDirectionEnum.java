package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 集成同步方向（契约 05 卷 §5.9 专项族 integration，字典 sync_direction）。
 * 20261116-chenweihua：真源 demo/integration.ts SyncDirection / syncDirectionLabel。
 */
@Getter
public enum PartnerSyncDirectionEnum {

    PULL("pull", "拉取（外部→伙伴）"),
    PUSH("push", "推送（伙伴→外部）"),
    BOTH("both", "双向");

    private final String code;
    private final String label;

    PartnerSyncDirectionEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerSyncDirectionEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerSyncDirectionEnum item : values()) {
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
        PartnerSyncDirectionEnum item = of(code);
        return item == null ? code : item.label;
    }
}