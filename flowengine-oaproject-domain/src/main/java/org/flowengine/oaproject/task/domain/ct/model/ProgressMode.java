package org.flowengine.oaproject.task.domain.ct.model;

/**
 * 20261116-chenweihua：进度模式（ct 重构 T0-03）
 * MANUAL 手工填报；ROLLUP 子任务加权卷积；WORKLOG 工时公式 已花费/(已花费+剩余)。
 */
public enum ProgressMode {

    MANUAL,
    ROLLUP,
    WORKLOG;

    public static ProgressMode of(String code) {
        if (code == null) {
            return MANUAL;
        }
        for (ProgressMode m : values()) {
            if (m.name().equalsIgnoreCase(code)) {
                return m;
            }
        }
        throw new IllegalArgumentException("未知进度模式: " + code);
    }
}