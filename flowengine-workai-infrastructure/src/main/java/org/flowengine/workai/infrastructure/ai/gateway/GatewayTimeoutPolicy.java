package org.flowengine.workai.infrastructure.ai.gateway;

import java.util.Locale;

import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;

/**
 * 网关超时分级策略：连接超时与读超时分开配置，慢模型走更长读超时。
 *
 * <p>兼容既有供应商配置：provider.timeoutSeconds > 0 时作为普通模型的读超时基准；
 * 慢模型命中时取「基准读超时」与 slowReadTimeoutMs 的较大值，绝不会因为旧配置
 * 把慢模型的读超时压短。非法/缺省配置一律回落到非零默认值。
 */
public final class GatewayTimeoutPolicy {

    private GatewayTimeoutPolicy() {
    }

    public record Timeouts(long connectTimeoutMs, long readTimeoutMs) {
    }

    public static Timeouts resolve(WorkAiGatewayProperties props, int providerTimeoutSeconds, String modelKey) {
        long connect = connectTimeoutMs(props);
        long normalRead = positive(props.getReadTimeoutMs(), WorkAiGatewayProperties.DEFAULT_READ_TIMEOUT_MS);
        long slowRead = positive(props.getSlowReadTimeoutMs(), WorkAiGatewayProperties.DEFAULT_SLOW_READ_TIMEOUT_MS);
        long baseRead = providerTimeoutSeconds > 0
                ? providerTimeoutSeconds * 1000L
                : normalRead;
        if (isSlowModel(props, modelKey)) {
            baseRead = Math.max(baseRead, slowRead);
        }
        return new Timeouts(connect, baseRead);
    }

    public static long connectTimeoutMs(WorkAiGatewayProperties props) {
        return positive(props.getConnectTimeoutMs(), WorkAiGatewayProperties.DEFAULT_CONNECT_TIMEOUT_MS);
    }

    public static boolean isSlowModel(WorkAiGatewayProperties props, String modelKey) {
        if (modelKey == null || modelKey.isBlank()) {
            return false;
        }
        String key = modelKey.toLowerCase(Locale.ROOT);
        String keywords = props.getSlowModelKeywords();
        if (keywords == null || keywords.isBlank()) {
            return false;
        }
        for (String raw : keywords.split(",")) {
            String keyword = raw.trim().toLowerCase(Locale.ROOT);
            if (!keyword.isEmpty() && key.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private static long positive(long value, long fallback) {
        return value > 0 ? value : fallback;
    }
}
