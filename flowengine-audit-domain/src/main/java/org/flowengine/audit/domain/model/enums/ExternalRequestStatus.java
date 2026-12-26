package org.flowengine.audit.domain.model.enums;

import java.util.Arrays;

/**
 * PBC 需求状态：UPLOADING 待上传 / UPLOADED 已上传 / RECEIVED 已签收 / CONFIRMED 已确认。
 */
public enum ExternalRequestStatus {

    UPLOADING("UPLOADING", "待上传"),
    UPLOADED("UPLOADED", "已上传"),
    RECEIVED("RECEIVED", "已签收"),
    CONFIRMED("CONFIRMED", "已确认");

    private final String code;

    private final String label;

    ExternalRequestStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static ExternalRequestStatus fromCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
