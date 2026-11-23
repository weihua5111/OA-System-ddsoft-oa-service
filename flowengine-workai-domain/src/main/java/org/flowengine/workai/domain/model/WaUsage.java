package org.flowengine.workai.domain.model;

/**
 * 一次模型调用的 token 用量。
 *
 * <p>上游不一定在流里回传 usage（取决于是否开启 include_usage），
 * 所以缺省值统一记 0，由调用方决定「0 = 未知」而不是「0 = 没花钱」。
 */
public record WaUsage(int promptTokens, int completionTokens) {

    public static final WaUsage UNKNOWN = new WaUsage(0, 0);

    public int totalTokens() {
        return promptTokens + completionTokens;
    }

    public boolean isKnown() {
        return promptTokens > 0 || completionTokens > 0;
    }
}
