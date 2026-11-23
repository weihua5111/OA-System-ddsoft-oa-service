package org.flowengine.workai.domain.model;

/**
 * 一个可用的模型连接（供应商 + 端点 + 模型名 + 凭证）。
 *
 * <p><b>密钥纪律</b>：{@code apiKey} 只允许从环境变量/数据库密文进来，
 * 不允许出现在日志、接口响应或异常信息里。本类刻意重写 {@code toString()}，
 * 因为 record 自动生成的 toString 会把密钥原样打印 —— 一次 debug 日志就能把 Key 漏出去。
 *
 * <p>为什么把凭证放在同一个值对象里：调用链只有「取配置 → 调模型」一步，
 * 拆成 ProviderConfig + Secret 两个对象会让应用层多依赖一个端口，
 * 而这一层并不需要独立的变化原因（密钥由外部的配置来源负责，领域层只负责携带）。
 */
public record WaProviderConfig(
        String providerKey,
        String displayName,
        String type,
        String baseUrl,
        String apiKey,
        String modelKey,
        String modelLabel,
        int timeoutSeconds,
        int maxOutputTokens) {

    /** 端点到模型名的稳定标识，前端选模型时用它定位 */
    public String modelId() {
        return providerKey + ":" + modelKey;
    }

    /** 三个必要项齐全才算「已配置」，缺一项就不该出现在可选列表里 */
    public boolean configured() {
        return notBlank(baseUrl) && notBlank(apiKey) && notBlank(modelKey);
    }

    public boolean keyConfigured() {
        return notBlank(apiKey);
    }

    /** 日志/错误信息里使用的脱敏串，永远不输出完整 Key */
    public String maskedApiKey() {
        if (!keyConfigured()) {
            return "<未配置>";
        }
        String key = apiKey.trim();
        if (key.length() <= 8) {
            return "****";
        }
        return key.substring(0, 4) + "****" + key.substring(key.length() - 4);
    }

    @Override
    public String toString() {
        return "WaProviderConfig[providerKey=" + providerKey
                + ", modelKey=" + modelKey
                + ", baseUrl=" + baseUrl
                + ", apiKey=" + maskedApiKey()
                + ", timeoutSeconds=" + timeoutSeconds
                + ", maxOutputTokens=" + maxOutputTokens + "]";
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
