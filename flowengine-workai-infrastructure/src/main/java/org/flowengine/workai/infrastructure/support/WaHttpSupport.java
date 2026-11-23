package org.flowengine.workai.infrastructure.support;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;

/**
 * WorkAi 适配器的零依赖小工具集。
 *
 * <p>刻意不复用 studio 模块里的同名工具：studio 是独立模块，按评审结论不引入依赖，
 * 这类 30 行的纯函数抄一份比跨模块耦合更安全（它的演进节奏与 WorkAi 无关）。
 */
public final class WaHttpSupport {

    private WaHttpSupport() {
    }

    /**
     * 把用户填的 base-url 规范化成「末尾无斜杠」的形式。
     *
     * <p>需要处理的三种常见写法：带/不带末尾斜杠、误把 /chat/completions 整段填进来。
     * 最后一种若直接拼会得到 {@code .../chat/completions/chat/completions}，
     * 报的是 404，用户很难看出是自己多填了一段 —— 所以这里主动剥掉后缀。
     */
    public static String normalizeBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return "";
        }
        String trimmed = baseUrl.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        String completionsSuffix = "/chat/completions";
        if (trimmed.endsWith(completionsSuffix)) {
            trimmed = trimmed.substring(0, trimmed.length() - completionsSuffix.length());
        }
        return trimmed;
    }

    /** 校验 base-url 是否是合法 http(s) 地址，避免把奇怪的字符串交给 HttpClient 抛 IllegalArgumentException */
    public static boolean isValidHttpUrl(String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) && uri.getHost() != null;
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    /** 读取错误响应体（限长），用于把上游的失败原因带给调用方 */
    public static String readBodyLimited(InputStream body, int maxBytes) {
        if (body == null) {
            return "";
        }
        try (InputStream stream = body) {
            byte[] bytes = stream.readNBytes(maxBytes);
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    /** 截断长文本（错误信息里只保留可读片段，避免把整个上游响应塞进 SSE） */
    public static String truncate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        String compact = text.replaceAll("\\s+", " ").trim();
        return compact.length() <= maxLength ? compact : compact.substring(0, maxLength) + "…";
    }

    /**
     * 清理异常信息里的换行与超长内容，并抹掉可能被上游回显的 Authorization 片段。
     *
     * <p>上游 4xx 响应有时会回显请求头，一旦原样进日志就等于把 Key 打印出来。
     */
    public static String sanitizeMessage(String message) {
        if (message == null || message.isBlank()) {
            return "未知错误";
        }
        String cleaned = message.replaceAll("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+", "Bearer ****");
        return truncate(cleaned, 240);
    }
}
