package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * POS 导入状态（契约 04 卷 §4.7 pos_import_status）。
 * 20261116-chenweihua：pending 待上传 / parsed 已解析 / failed 格式不支持。
 */
@Getter
public enum PartnerPosImportStatusEnum {

    PENDING("pending", "待上传"),
    PARSED("parsed", "已解析"),
    FAILED("failed", "格式不支持");

    private final String code;
    private final String label;

    PartnerPosImportStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerPosImportStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerPosImportStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }
}
