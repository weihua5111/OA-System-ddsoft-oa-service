package org.flowengine.asset.domain.enums;

import java.util.Arrays;

/**
 * 属性模板字段类型。select/multi_select 的选项存 text JSON，不引入第二个 JSON 列类型。
 */
public enum AttrType {

    TEXT("text"), NUMBER("number"), DATE("date"), SELECT("select"),
    MULTI_SELECT("multi_select"), BOOLEAN("boolean"), TEXTAREA("textarea");

    private final String code;

    AttrType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static boolean isValid(String value) {
        return value != null && Arrays.stream(values()).anyMatch(t -> t.code.equals(value));
    }
}
