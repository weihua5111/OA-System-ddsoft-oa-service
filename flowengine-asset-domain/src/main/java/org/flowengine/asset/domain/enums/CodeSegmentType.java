package org.flowengine.asset.domain.enums;

import java.util.Arrays;

/**
 * 编码段类型。段序列存 text JSON，新增段型只需改本枚举与引擎，不动表结构。
 */
public enum CodeSegmentType {

    CONSTANT("constant"), CATEGORY_CODE("category_code"), ORG_CODE("org_code"),
    LOCATION_CODE("location_code"), YEAR("year"), YEAR_MONTH("yearmonth"),
    SEQ("seq"), SEPARATOR("separator");

    public final String code;

    CodeSegmentType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static boolean isValid(String value) {
        return value != null && Arrays.stream(values()).anyMatch(t -> t.code.equals(value));
    }
}
