package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * 评价报告状态：DRAFT 草稿 / REVIEWING 复核中 / REVIEWED 复核通过 / ISSUED 已签发 / REVISED 已更正。
 */
public enum EvalReportStatus {

    DRAFT("DRAFT", "草稿"),
    REVIEWING("REVIEWING", "复核中"),
    REVIEWED("REVIEWED", "复核通过"),
    ISSUED("ISSUED", "已签发"),
    REVISED("REVISED", "已更正");

    private final String code;

    private final String label;

    EvalReportStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static EvalReportStatus fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
