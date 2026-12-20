package org.flowengine.asset.domain.enums;

import java.util.Arrays;

/**
 * 位置类型。编码小写，与前端下拉值逐字一致。
 */
public enum LocationType {

    PARK("park"), BUILDING("building"), FLOOR("floor"),
    ROOM("room"), BIN("bin"), VIRTUAL("virtual");

    private final String code;

    LocationType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static boolean isValid(String value) {
        return value != null && Arrays.stream(values()).anyMatch(t -> t.code.equals(value));
    }
}
