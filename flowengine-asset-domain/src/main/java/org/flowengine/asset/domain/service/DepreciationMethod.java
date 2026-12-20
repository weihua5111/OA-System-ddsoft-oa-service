package org.flowengine.asset.domain.service;

/**
 * 折旧算法枚举。为什么单独建模：算法选择是资产的建卡快照字段，
 * 变更不应影响存量计提口径，策略类按 code 选择而非按字符串散落判断。
 */
public enum DepreciationMethod {

    STRAIGHT_LINE("STRAIGHT_LINE"),
    DOUBLE_DECLINING("DOUBLE_DECLINING"),
    UNITS_OF_PRODUCTION("UNITS_OF_PRODUCTION");

    private final String code;

    DepreciationMethod(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static DepreciationMethod of(String code) {
        if (code == null) {
            return STRAIGHT_LINE;
        }
        for (DepreciationMethod m : values()) {
            if (m.code.equalsIgnoreCase(code)) {
                return m;
            }
        }
        throw new IllegalArgumentException("[ASSET_001] 不支持的折旧方法：" + code);
    }
}
