package org.flowengine.asset.domain.enums;

import java.util.Arrays;

/**
 * 重打原因。强制留痕，禁止空值：审计要能回答「为什么这张标签被作废」。
 */
public enum LabelReason {

    DAMAGE("DAMAGE"), LOST("LOST"), INFO_CHANGED("INFO_CHANGED"), FIRST_PRINT("FIRST_PRINT");

    private final String code;

    LabelReason(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static boolean isValid(String value) {
        return value != null && Arrays.stream(values()).anyMatch(t -> t.code.equals(value));
    }
}
