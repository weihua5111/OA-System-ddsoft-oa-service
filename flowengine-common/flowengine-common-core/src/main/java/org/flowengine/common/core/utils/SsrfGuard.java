package org.flowengine.common.core.utils;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;

import java.net.InetAddress;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * SSRF 出站地址守卫（统一实现，供 N-02 / N-12 / M-02 / M-05 共用）。
 *
 * <p><b>为什么需要它</b>：项目里存在多处「地址由使用者配置、由服务端发起请求」的能力
 * （工作流 API 数据源、接口配置测试、JDBC 连接测试）。这些入口一旦不限制目标地址，
 * 攻击者就能把请求指向云元数据（{@code 169.254.169.254}）、内网服务或本机端口，
 * 并借由响应回显完成内网探测与数据读取。
 *
 * <p><b>本类只做「目标地址是否允许」的判定，不负责发请求</b>。调用方必须在
 * <b>每次</b>发起请求前调用 {@link #assertUrlAllowed(String)}，并关闭自动跟随重定向
 * （否则 302 可以把一次合法请求跳到 {@code 127.0.0.1}）。
 *
 * <p><b>放行白名单</b>：配置项 {@code flowengine.security.ssrf.allowed-hosts}
 * （逗号分隔的主机名或 IP 字面量）命中时直接放行，用于保留「确实要访问内网业务系统」
 * 的既有数据源。白名单只匹配 host，不做通配，避免 {@code *.internal} 这类过宽规则。
 *
 * <p><b>已知残余风险</b>：本类先解析域名、再由 HTTP 客户端二次解析，理论上存在
 * DNS rebinding 窗口（解析结果在两次查询间变化）。要彻底消除需在连接层固定 IP，
 * 当前 HTTP 客户端（Hutool）不支持，故作为残余风险记录在
 * {@code docs/20261018-鉴权收口与M-02修复.md}。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Slf4j
public final class SsrfGuard {

    /** 仅允许的协议：file/ftp/gopher/jar 等一律拒绝。 */
    private static final Set<String> ALLOWED_SCHEMES = Set.of("http", "https");

    /** 主机名字面量黑名单（即使 DNS 解析结果落在公网，也不允许）。 */
    private static final Set<String> BLOCKED_HOST_NAMES = Set.of(
            "localhost", "localhost.localdomain", "ip6-localhost", "ip6-loopback",
            "metadata", "metadata.google.internal", "metadata.azure.internal");

    /** 放行白名单配置项。 */
    private static final String ALLOWED_HOSTS_PROPERTY = "flowengine.security.ssrf.allowed-hosts";

    private SsrfGuard() {
    }

    /**
     * 校验目标 URL 是否允许出站访问。
     *
     * @param rawUrl 待校验地址
     * @throws SecurityException 协议非法、主机非法或解析结果落在内网/保留网段时抛出
     */
    public static void assertUrlAllowed(String rawUrl) {
        URL url = parse(rawUrl);
        String host = url.getHost();
        if (StrUtil.isBlank(host)) {
            throw new SecurityException("SSRF 拦截：URL 缺少主机名");
        }

        String normalizedHost = host.toLowerCase(Locale.ROOT);
        if (BLOCKED_HOST_NAMES.contains(normalizedHost)) {
            throw new SecurityException("SSRF 拦截：禁止访问主机 " + host);
        }
        if (isAllowlisted(normalizedHost)) {
            log.debug("SSRF 白名单放行: host={}", host);
            return;
        }

        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException e) {
            throw new SecurityException("SSRF 拦截：域名无法解析 " + host);
        }
        for (InetAddress address : addresses) {
            if (isBlockedAddress(address)) {
                throw new SecurityException("SSRF 拦截：主机 " + host + " 解析到受限地址 "
                        + address.getHostAddress());
            }
        }
    }

    /**
     * 判断给定地址是否属于「不允许出站」的范围。
     *
     * @param address 已解析地址
     * @return true 表示必须拦截
     */
    public static boolean isBlockedAddress(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress()
                || address.isLinkLocalAddress() || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = address.getAddress();
        if (bytes.length == 4) {
            return isBlockedIpv4(bytes, 0);
        }
        if (bytes.length == 16) {
            // fc00::/7 唯一本地地址
            if ((bytes[0] & 0xFE) == 0xFC) {
                return true;
            }
            // IPv4-mapped（::ffff:a.b.c.d）按 IPv4 规则再判一次，否则可绕过 127.0.0.1 检查
            if (isIpv4Mapped(bytes)) {
                return isBlockedIpv4(bytes, 12);
            }
        }
        return false;
    }

    private static boolean isBlockedIpv4(byte[] bytes, int offset) {
        int first = bytes[offset] & 0xFF;
        int second = bytes[offset + 1] & 0xFF;
        int third = bytes[offset + 2] & 0xFF;
        // 0.0.0.0/8：本网络
        if (first == 0) {
            return true;
        }
        // 100.64.0.0/10：运营商级 NAT，云厂商常在此段暴露内部服务
        if (first == 100 && second >= 64 && second <= 127) {
            return true;
        }
        // 169.254.0.0/16：链路本地，含云元数据 169.254.169.254
        if (first == 169 && second == 254) {
            return true;
        }
        // 192.0.0.0/24：IETF 协议分配
        if (first == 192 && second == 0 && third == 0) {
            return true;
        }
        // 198.18.0.0/15：基准测试网段
        if (first == 198 && (second == 18 || second == 19)) {
            return true;
        }
        // 240.0.0.0/4：保留（含 255.255.255.255 广播）
        return first >= 240;
    }

    /**
     * 把 IPv4 映射的 IPv6 地址（{@code ::ffff:a.b.c.d}）还原成对应的 IPv4 地址。
     *
     * <p>20261018-chenweihua：调用方需要按「是不是本机地址」做分支时必须先归一化。
     * {@code ::ffff:127.0.0.1} 的 {@code isLoopbackAddress()} 返回 false
     * （它被识别成 IPv6，而回环段是 {@code ::1}），不做还原就会把本机地址当成普通公网地址放行。</p>
     *
     * @param address 原始地址
     * @return 映射地址对应的 IPv4 地址；不是映射形式时原样返回
     */
    public static InetAddress normalizeMapped(InetAddress address) {
        byte[] bytes = address.getAddress();
        if (bytes.length == 16 && isIpv4Mapped(bytes)) {
            try {
                return InetAddress.getByAddress(new byte[]{bytes[12], bytes[13], bytes[14], bytes[15]});
            } catch (UnknownHostException e) {
                // 4 字节地址构造失败属理论异常，保留原地址由后续判定兜底
                return address;
            }
        }
        return address;
    }

    private static boolean isIpv4Mapped(byte[] bytes) {
        if (bytes.length != 16) {
            return false;
        }
        for (int i = 0; i < 10; i++) {
            if (bytes[i] != 0) {
                return false;
            }
        }
        return (bytes[10] & 0xFF) == 0xFF && (bytes[11] & 0xFF) == 0xFF;
    }

    private static boolean isAllowlisted(String normalizedHost) {
        return allowedHosts().contains(normalizedHost);
    }

    private static Set<String> allowedHosts() {
        String raw = readAllowedHostsProperty();
        if (StrUtil.isBlank(raw)) {
            return Set.of();
        }
        Set<String> hosts = new LinkedHashSet<>();
        Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(StrUtil::isNotBlank)
                .map(h -> h.toLowerCase(Locale.ROOT))
                .forEach(hosts::add);
        return hosts;
    }

    /**
     * 读取白名单配置。优先系统属性（便于测试与启动参数覆盖），其次 Spring Environment。
     * Spring 上下文不可用（单元测试、工具类静态调用）时按「无白名单」处理，即全部走拦截逻辑。
     */
    private static String readAllowedHostsProperty() {
        String fromSystem = System.getProperty(ALLOWED_HOSTS_PROPERTY);
        if (StrUtil.isNotBlank(fromSystem)) {
            return fromSystem;
        }
        try {
            Environment environment = SpringUtils.getBean(Environment.class);
            return environment == null ? null : environment.getProperty(ALLOWED_HOSTS_PROPERTY);
        } catch (Exception | LinkageError e) {
            // Spring 上下文未就绪（单元测试、静态工具调用）时按「无白名单」处理：
            // 宁可走拦截逻辑，也不能因为拿不到配置就放行。
            return null;
        }
    }

    private static URL parse(String rawUrl) {
        if (StrUtil.isBlank(rawUrl)) {
            throw new SecurityException("SSRF 拦截：URL 为空");
        }
        String trimmed = rawUrl.trim();
        URI uri;
        try {
            uri = new URI(trimmed);
        } catch (URISyntaxException e) {
            throw new SecurityException("SSRF 拦截：URL 格式非法");
        }
        String scheme = uri.getScheme();
        if (scheme == null || !ALLOWED_SCHEMES.contains(scheme.toLowerCase(Locale.ROOT))) {
            throw new SecurityException("SSRF 拦截：仅允许 http/https，实际为 " + scheme);
        }
        try {
            return uri.toURL();
        } catch (MalformedURLException e) {
            throw new SecurityException("SSRF 拦截：URL 格式非法");
        }
    }
}
