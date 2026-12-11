package org.flowengine.im.domain.model.value;

/**
 * IM 用户规模档位（20261212 R6-6 端口化，从实现类内嵌枚举迁到领域层）。
 *
 * <p>原为 {@code ImDynamicConfigService.UserScale}（infrastructure 的内嵌枚举），
 * 常量、区间与 {@code getScale} 判定原样保留，语义完全不变。
 * {@code name} 字段（中文标签，区别于枚举 {@code name()}）由 private 放宽为 public：
 * 原内嵌时外层服务类日志直接读该私有字段，搬出后为保持实现体零改动而放宽。
 */
public enum ImUserScale {
    TINY("微小规模", 0, 100),
    SMALL("小规模", 100, 500),
    MEDIUM_SMALL("中小规模", 500, 1000),
    MEDIUM("中规模", 1000, 2500),
    MEDIUM_LARGE("中大规模", 2500, 5000),
    LARGE("大规模", 5000, 7500),
    EXTRA_LARGE("超大规模", 7500, 10000),
    HUGE("极大规模", 10000, 20000),
    MASSIVE("海量规模", 20000, Integer.MAX_VALUE);

    public final String name;
    public final int minUsers;
    public final int maxUsers;

    ImUserScale(String name, int minUsers, int maxUsers) {
        this.name = name;
        this.minUsers = minUsers;
        this.maxUsers = maxUsers;
    }

    public static ImUserScale getScale(int onlineUsers) {
        for (ImUserScale scale : values()) {
            if (onlineUsers >= scale.minUsers && onlineUsers < scale.maxUsers) {
                return scale;
            }
        }
        return MASSIVE;
    }
}