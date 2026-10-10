package org.flowengine.okr.domain.enums;

/**
 * 阻塞项状态。
 * 20261010-chenweihua：方案 §4 M5「三选一强制决策、升级」。
 */
public enum BlockerStatusEnum {

    /** 未解决 */
    OPEN("open", "未解决"),
    /** 处理中 */
    RESOLVING("resolving", "处理中"),
    /** 已解决 */
    RESOLVED("resolved", "已解决"),
    /** 已关闭（不解决也认了，必须留原因） */
    CLOSED("closed", "已关闭");

    private final String code;
    private final String label;

    BlockerStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static BlockerStatusEnum ofCode(String code) {
        for (BlockerStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return OPEN;
    }

    /** 是否仍算「未了结」——风险看板只捞未了结的，已解决的不该继续占屏 */
    public boolean isOpen() {
        return this == OPEN || this == RESOLVING;
    }
}
