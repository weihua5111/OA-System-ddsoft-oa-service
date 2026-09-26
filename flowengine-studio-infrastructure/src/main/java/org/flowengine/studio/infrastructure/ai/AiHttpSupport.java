package org.flowengine.studio.infrastructure.ai;

import org.flowengine.studio.domain.ai.AiProviderException;

import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Locale;

/**
 * 上游错误脱敏、消息裁剪与出站地址校验。
 * <p>
 * 出站地址校验用于阻断 SSRF：AI 供应商的 baseUrl 由用户在界面上填写，
 * 若不加约束，可让服务端去访问内网服务或云厂商元数据地址（169.254.169.254），
 * 并把响应内容带回给调用方。
 */
public final class AiHttpSupport {

    /**
     * 内网自建 AI 网关的放行开关。默认关闭；确需访问内网地址时由运维通过环境变量开启。
     */
    private static final String ALLOW_PRIVATE_HOSTS_ENV = "STUDIO_AI_ALLOW_PRIVATE_HOSTS";

    /** 云厂商元数据常用主机名，显式拒绝，避免仅靠 IP 段判断被绕过 */
    private static final String[] FORBIDDEN_HOSTS = {
            "metadata", "metadata.google.internal", "metadata.goog", "instance-data"
    };

    private AiHttpSupport() {
    }

    public static String sanitizeMessage(String message) {
        if (message == null || message.isBlank()) {
            return "AI 上游调用失败";
        }
        String cleaned = message
                .replaceAll("(?i)(authorization\\s*[:=]\\s*)\\S+", "$1***")
                .replaceAll("(?i)(api[_-]?key\\s*[:=]\\s*)\\S+", "$1***")
                .replaceAll("(?i)(x-api-key\\s*[:=]\\s*)\\S+", "$1***")
                .replaceAll("sk-[A-Za-z0-9_-]{8,}", "sk-***");
        return truncate(cleaned, 240);
    }

    public static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max) + "...";
    }

    public static AiProviderException fail(String message) {
        return new AiProviderException(sanitizeMessage(message));
    }

    public static AiProviderException fail(String message, Throwable cause) {
        return new AiProviderException(sanitizeMessage(message), cause);
    }

    /**
     * 归一化为不带结尾斜杠的地址，并校验目标主机不在内网、链路本地或未经批准的本机范围内。
     * 本机地址仅在 http 下放行，用于 Ollama 等本地模型服务。
     */
    public static String normalizeBaseUrl(String baseUrl, String fallback) {
        String value = (baseUrl == null || baseUrl.isBlank()) ? fallback : baseUrl.trim();
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        assertPublicEndpoint(value);
        return value;
    }

    /**
     * 校验出站地址：协议限 http/https，主机不得是内网、链路本地或未经批准的本机地址。
     */
    private static void assertPublicEndpoint(String url) {
        if (url == null || url.isBlank()) {
            throw new AiProviderException("AI 服务地址为空");
        }
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw new AiProviderException("AI 服务地址格式非法");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"https".equals(scheme) && !"http".equals(scheme)) {
            throw new AiProviderException("AI 服务地址仅支持 http/https");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new AiProviderException("AI 服务地址缺少主机名");
        }
        String lowerHost = host.toLowerCase(Locale.ROOT);
        for (String forbidden : FORBIDDEN_HOSTS) {
            if (forbidden.equals(lowerHost) || lowerHost.endsWith("." + forbidden)) {
                throw new AiProviderException("AI 服务地址指向元数据服务，已拒绝");
            }
        }

        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (Exception e) {
            // 解析失败时交由后续真实请求失败，不在校验阶段误拒；
            // 无法解析的域名本身也访问不到内网目标，风险可控
            org.slf4j.LoggerFactory.getLogger(AiHttpSupport.class)
                    .warn("[StudioAI] AI 服务地址解析失败，跳过主机校验: host={}", host);
            return;
        }
        boolean allowPrivate = Boolean.parseBoolean(System.getenv(ALLOW_PRIVATE_HOSTS_ENV));
        for (InetAddress address : Arrays.asList(addresses)) {
            if (address.isLinkLocalAddress() || address.isAnyLocalAddress() || address.isMulticastAddress()) {
                throw new AiProviderException("AI 服务地址指向链路本地/通配地址，已拒绝");
            }
            if (address.isLoopbackAddress()) {
                // 本机地址仅允许 http 访问：本地模型服务通常不提供 https
                if (!"http".equals(scheme)) {
                    throw new AiProviderException("AI 服务地址指向本机，仅允许 http 协议");
                }
                continue;
            }
            if (!allowPrivate && address.isSiteLocalAddress()) {
                throw new AiProviderException("AI 服务地址指向内网，已拒绝；如需访问内网网关请设置环境变量 "
                        + ALLOW_PRIVATE_HOSTS_ENV + "=true");
            }
        }
    }
}
