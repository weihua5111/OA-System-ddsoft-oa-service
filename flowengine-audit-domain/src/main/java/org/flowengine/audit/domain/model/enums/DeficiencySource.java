package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 缺陷来源：TEST 控制测试 / CSA 内控自评 / EXTERNAL 外审发现 / MANUAL 手工登记。
 */
public enum DeficiencySource {

    TEST("TEST", "控制测试"),
    CSA("CSA", "内控自评"),
    EXTERNAL("EXTERNAL", "外审发现"),
    MANUAL("MANUAL", "手工登记");

    private final String code;

    private final String label;

    DeficiencySource(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static DeficiencySource fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
