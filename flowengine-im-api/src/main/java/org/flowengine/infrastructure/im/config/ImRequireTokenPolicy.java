package org.flowengine.infrastructure.im.config;

import org.slf4j.Logger;

import java.util.Arrays;

/**
 * M5：{@code require-token=false} 配置风险守卫。
 * <p>
 * 默认应为 true；本地可关，prod profile 下拒绝启动。不改 CORS / Origin 策略。
 */
public final class ImRequireTokenPolicy {

    private ImRequireTokenPolicy() {
    }

    /**
     * @param requireToken  当前配置值
     * @param channelLabel  如 {@code websocket} / {@code webtransport}
     * @param activeProfiles {@code spring.profiles.active}（逗号分隔，可空）
     * @param log           日志器
     * @throws IllegalStateException prod 且 requireToken=false
     */
    public static void assertSafeOrWarn(boolean requireToken,
                                        String channelLabel,
                                        String activeProfiles,
                                        Logger log) {
        if (requireToken) {
            return;
        }
        String msg = "[IM-" + channelLabel + "] SECURITY: require-token=false — "
                + "path/query userId 被信任。仅允许本地调试；CORS/Origin 策略未改动。";
        if (isProdProfile(activeProfiles)) {
            throw new IllegalStateException(msg + " Refusing to start under prod.");
        }
        if (log != null) {
            log.error(msg + " Local/debug only.");
        }
    }

    static boolean isProdProfile(String activeProfiles) {
        if (activeProfiles == null || activeProfiles.isBlank()) {
            return false;
        }
        return Arrays.stream(activeProfiles.split(","))
                .map(String::trim)
                .anyMatch(p -> p.equalsIgnoreCase("prod") || p.equalsIgnoreCase("production"));
    }
}
