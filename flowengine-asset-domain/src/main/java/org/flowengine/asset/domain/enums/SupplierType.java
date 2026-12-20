package org.flowengine.asset.domain.enums;

import java.util.Arrays;

/**
 * 供应商类型。厂商与经销商分开，避免后续按「原厂质保」筛选时无法区分。
 */
public enum SupplierType {

    MANUFACTURER("manufacturer"), DEALER("dealer"),
    SERVICE("service"), LESSOR("lessor");

    private final String code;

    SupplierType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static boolean isValid(String value) {
        return value != null && Arrays.stream(values()).anyMatch(t -> t.code.equals(value));
    }
}
