package org.flowengine.studio.domain.ai;

import org.flowengine.common.core.utils.SsrfGuard;

import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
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

    /** 拒绝内网地址时统一附带的放行说明，让使用方知道该走哪个开关而不是以为配错了 */
    private static final String PRIVATE_HOSTS_HINT =
            "；如需访问内网网关请设置环境变量 " + ALLOW_PRIVATE_HOSTS_ENV + "=true";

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
                .replaceAll("(?i)(bearer\\s+)[A-Za-z0-9._~+/=-]{6,}", "$1***")
                .replaceAll("(?i)((?:access[_-]?token|refresh[_-]?token|token|password|passwd|pwd|secret|client[_-]?secret)\\s*[:=]\\s*)[\"']?[^\\s&\"';,]+", "$1***")
                .replaceAll("(?i)((?:set-)?cookie\\s*[:=]\\s*)[^\\r\\n]+", "$1***")
                .replaceAll("(https?://)[^/\\s:@]+:[^/\\s@]+@", "$1***:***@")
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
        } catch (UnknownHostException e) {
            // 解析失败必须拒绝，不能放行。
            // 原实现是 warn 一句就 return，等于「校验不了就不校验」，
            // 而 baseUrl 由用户在界面填写，放行就把 SSRF 的判断权交给了 DNS。
            // 解析不出来的域名随后的真实请求同样连不上，提前拒绝不损失可用性。
            org.slf4j.LoggerFactory.getLogger(AiHttpSupport.class)
                    .warn("[StudioAI] AI 服务地址解析失败，已拒绝: host={}", host);
            throw new AiProviderException("AI 服务地址无法解析，已拒绝");
        }
        boolean allowPrivate = Boolean.parseBoolean(System.getenv(ALLOW_PRIVATE_HOSTS_ENV));
        for (InetAddress address : addresses) {
            assertAddressAllowed(address, scheme, allowPrivate);
        }
    }

    /**
     * 逐个地址判定是否放行。
     *
     * <p>：地址分类统一交给 {@link SsrfGuard}，本类只额外表达
     * 「本机地址在 http 下放行」这一条 AI 场景专属例外（Ollama 等本地模型服务只提供 http）。
     *
     * <p>原实现自己判网段，漏了两类地址：{@code ::ffff:169.254.169.254} 这类 IPv4 映射地址
     * （真实 IP 在低 4 字节，而 {@code isSiteLocalAddress()} 只看已废弃的 {@code fec0::/10}，
     * 恒返回 false），以及 {@code fc00::/7} 唯一本地地址（等价于 IPv4 的 10.0.0.0/8）。
     * 两者都能把请求指到内网与云元数据。两处 IP 判定与 SsrfGuard 重复也是隐患本身 ——
     * 两份网段清单迟早会各改各的，所以这里不再各自维护。</p>
     */
    private static void assertAddressAllowed(InetAddress address, String scheme, boolean allowPrivate) {
        // 必须先归一化：::ffff:127.0.0.1 的 isLoopbackAddress() 为 false
        InetAddress target = SsrfGuard.normalizeMapped(address);
        if (target.isLoopbackAddress()) {
            // 本机地址仅允许 http 访问：本地模型服务通常不提供 https
            if (!"http".equals(scheme)) {
                throw new AiProviderException("AI 服务地址指向本机，仅允许 http 协议");
            }
            return;
        }
        if (!allowPrivate && SsrfGuard.isBlockedAddress(target)) {
            throw new AiProviderException("AI 服务地址指向内网，已拒绝" + PRIVATE_HOSTS_HINT);
        }
    }
}
