package org.flowengine.asset.domain.enums;

import java.util.Arrays;

/**
 * 事件流水类型。M1 只产生建卡与编辑类事件，单据类留给 M2。
 */
public enum EventType {

    ASSET_CREATED("ASSET_CREATED"), STATUS_CHANGED("STATUS_CHANGED"),
    EDITED("EDITED"), LABEL_GENERATED("LABEL_GENERATED"),
    ATTACHMENT_ADDED("ATTACHMENT_ADDED"), ATTACHMENT_REMOVED("ATTACHMENT_REMOVED"),
    GROUP_CHANGED("GROUP_CHANGED");

    private final String code;

    EventType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static boolean isValid(String value) {
        return value != null && Arrays.stream(values()).anyMatch(t -> t.code.equals(value));
    }
}
