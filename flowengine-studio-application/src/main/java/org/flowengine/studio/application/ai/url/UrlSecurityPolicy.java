package org.flowengine.studio.application.ai.url;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 20261227-chenweihua STUDIO-AI-22 WP1：受控 URL 安全策略（SSRF 防护核心，纯 Java 可单测）。
 * <ul>
 *   <li>仅允许 http/https；拒绝 userinfo 凭据；端口白名单（默认 80/443）；域名白名单（可空）；</li>
 *   <li>默认拦截内网/环回/元数据地址：127/8、10/8、172.16/12、192.168/16、169.254/16、100.64/10、
 *       0/8、224/4、240/4 及文档/基准保留段；IPv6 ::1、::、fc00::/7、fe80::/10、ff00::/8、IPv4 映射/兼容地址；</li>
 *   <li>十进制/十六进制/八进制/简写 IPv4 主机名按 WHATWG 规则归一后校验，非法数值主机名直接拒绝；</li>
 *   <li>域名解析后对全部地址二次校验（防 DNS rebinding 的第一道校验；worker 进程连接前再次解析校验，
 *       主文档连接固定到已校验地址；重定向逐跳重新调用本策略）；</li>
 *   <li>内网白名单（internal-allowlist）仅由运营方部署配置（默认空）；元数据/链路本地地址即使白名单也拒绝。</li>
 * </ul>
 */
@Component
public class UrlSecurityPolicy {

    /** DNS 解析端口（单测可注入桩实现模拟 DNS rebinding / 内网解析）。 */
    @FunctionalInterface
    public interface DnsResolver {
        List<String> resolve(String host) throws UnknownHostException;
    }

    public record Target(
            String normalizedUrl,
            String scheme,
            String host,
            int port,
            List<String> resolvedAddresses,
            boolean internalAllowed
    ) {
    }

    public record IpInfo(boolean valid, int family, String normalized, boolean privateAddress, boolean metadata) {
        public static IpInfo invalid() {
            return new IpInfo(false, 0, null, true, false);
        }
    }

    private static final Pattern SCHEME = Pattern.compile("^([A-Za-z][A-Za-z0-9+.-]*)://(.+)$");
    private static final int MAX_URL_LENGTH = 2048;

    private static final Set<String> BLOCKED_HOSTNAMES = Set.of(
            "localhost", "metadata", "instance-data", "metadata.google.internal", "metadata.goog",
            "metadata.azure.internal", "metadata.platformequinix.com");
    private static final List<String> BLOCKED_SUFFIXES = List.of(
            ".localhost", ".local", ".internal", ".localdomain", ".home.arpa");
    private static final Set<String> METADATA_HOSTNAMES = Set.of(
            "metadata.google.internal", "metadata.goog", "metadata", "instance-data",
            "metadata.azure.internal", "metadata.platformequinix.com");

    private final UrlSettings settings;
    private final DnsResolver resolver;

    @Autowired
    public UrlSecurityPolicy(UrlSettings settings) {
        this(settings, UrlSecurityPolicy::systemResolve);
    }

    public UrlSecurityPolicy(UrlSettings settings, DnsResolver resolver) {
        this.settings = settings == null ? new UrlSettings() : settings;
        this.resolver = resolver == null ? UrlSecurityPolicy::systemResolve : resolver;
    }

    public Target validate(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new UrlException(UrlConstants.ERR_INVALID_URL, "URL 不能为空");
        }
        String trimmed = rawUrl.trim();
        if (trimmed.length() > MAX_URL_LENGTH) {
            throw new UrlException(UrlConstants.ERR_INVALID_URL, "URL 长度超过 " + MAX_URL_LENGTH);
        }
        Matcher schemeMatcher = SCHEME.matcher(trimmed);
        if (!schemeMatcher.matches()) {
            throw new UrlException(UrlConstants.ERR_INVALID_URL, "URL 语法非法（缺少协议头）");
        }
        String scheme = schemeMatcher.group(1).toLowerCase(Locale.ROOT);
        if (!UrlConstants.ALLOWED_SCHEMES.contains(scheme)) {
            throw new UrlException(UrlConstants.ERR_SCHEME_NOT_ALLOWED,
                    "仅允许 http/https，拒绝协议: " + scheme);
        }
        URL url;
        try {
            url = new URL(trimmed);
        } catch (MalformedURLException e) {
            throw new UrlException(UrlConstants.ERR_INVALID_URL, "URL 语法非法");
        }
        String authority = url.getAuthority();
        if (url.getUserInfo() != null || (authority != null && authority.contains("@"))) {
            throw new UrlException(UrlConstants.ERR_USERINFO_NOT_ALLOWED, "URL 不允许携带 userinfo 凭据");
        }
        String host = normalizeHost(url.getHost());
        if (host.isEmpty()) {
            throw new UrlException(UrlConstants.ERR_INVALID_HOST, "URL 缺少主机名");
        }
        if (host.contains(" ") || host.contains("%") || host.chars().anyMatch(c -> c < 0x20)) {
            throw new UrlException(UrlConstants.ERR_INVALID_HOST, "URL 主机名包含非法字符");
        }
        boolean internalAllowed = hostMatchesList(host, settings.internalAllowlistEntries());
        if (METADATA_HOSTNAMES.contains(host)) {
            throw new UrlException(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS,
                    "拒绝访问元数据主机: " + host);
        }
        if ((BLOCKED_HOSTNAMES.contains(host) || BLOCKED_SUFFIXES.stream().anyMatch(host::endsWith))
                && !internalAllowed) {
            throw new UrlException(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS,
                    "主机名属于本地/内网保留域名: " + host);
        }
        int port = url.getPort();
        if (port < 0) {
            port = "https".equals(scheme) ? 443 : 80;
        }
        if (!settings.allowedPortSet().contains(port)) {
            throw new UrlException(UrlConstants.ERR_PORT_NOT_ALLOWED,
                    "端口 " + port + " 不在允许列表内");
        }
        List<String> allowedDomains = settings.allowedDomainList();
        if (!allowedDomains.isEmpty() && !hostMatchesList(host, allowedDomains)) {
            throw new UrlException(UrlConstants.ERR_DOMAIN_NOT_ALLOWED,
                    "主机 " + host + " 不在域名白名单内");
        }

        List<String> addresses = new ArrayList<>();
        String ipLiteral = resolveIpLiteral(host, internalAllowed);
        if (ipLiteral != null) {
            IpInfo info = classifyIp(ipLiteral);
            if (!info.valid()) {
                throw new UrlException(UrlConstants.ERR_INVALID_HOST, "非法 IP 地址: " + host);
            }
            checkAddressAllowed(info, internalAllowed, host);
            addresses.add(info.normalized());
        } else {
            if (!host.contains(".") && !internalAllowed) {
                throw new UrlException(UrlConstants.ERR_HOST_NOT_PUBLIC,
                        "单标签内网主机名不允许访问: " + host);
            }
            List<String> resolved;
            try {
                resolved = resolver.resolve(host);
            } catch (UnknownHostException | RuntimeException e) {
                throw new UrlException(UrlConstants.ERR_DNS_FAILED, "目标主机 DNS 解析失败: " + host, true);
            }
            if (resolved == null || resolved.isEmpty()) {
                throw new UrlException(UrlConstants.ERR_DNS_FAILED, "目标主机 DNS 无记录: " + host);
            }
            Set<String> unique = new LinkedHashSet<>();
            for (String address : resolved) {
                IpInfo info = classifyIp(address);
                if (!info.valid()) {
                    throw new UrlException(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS,
                            "DNS 返回非法地址: " + host);
                }
                checkAddressAllowed(info, internalAllowed, host);
                unique.add(info.normalized());
            }
            addresses.addAll(unique);
        }
        return new Target(url.toString(), scheme, host, port, List.copyOf(addresses), internalAllowed);
    }

    /** 重定向逐跳校验：把 Location 相对当前 URL 解析后完整重新校验（协议/主机/端口/白名单/DNS/IP）。 */
    public Target validateRedirect(Target previous, String location) {
        if (previous == null) {
            throw new UrlException(UrlConstants.ERR_INVALID_URL, "缺少当前 URL 上下文");
        }
        if (location == null || location.isBlank()) {
            throw new UrlException(UrlConstants.ERR_INVALID_URL, "重定向 Location 为空");
        }
        String next;
        try {
            URL base = new URL(previous.normalizedUrl());
            next = new URL(base, location.trim()).toString();
        } catch (MalformedURLException e) {
            throw new UrlException(UrlConstants.ERR_INVALID_URL, "重定向 Location 非法");
        }
        Matcher schemeMatcher = SCHEME.matcher(next);
        if (!schemeMatcher.matches()) {
            throw new UrlException(UrlConstants.ERR_SCHEME_NOT_ALLOWED, "重定向目标协议不允许（仅 http/https）");
        }
        return validate(next);
    }

    /** 将主机名归一为 IP 字面量（IPv4 点分/数值写法、IPv6）；非 IP 主机名返回 null。 */
    public static String resolveIpLiteral(String host, boolean allowListed) {
        if (host == null) {
            return null;
        }
        String h = normalizeHost(host);
        if (h.contains(":")) {
            return h;
        }
        if (isNumericHostname(h)) {
            // 先按 WHATWG 数值规则归一（覆盖十进制整数/十六进制/八进制/简写点分，避免 0177.0.0.1 被误当十进制）
            String parsed = parseIpv4NumericHost(h);
            if (parsed == null) {
                throw new UrlException(UrlConstants.ERR_INVALID_HOST, "非法 IPv4 数值写法: " + host);
            }
            return parsed;
        }
        return null;
    }

    public static IpInfo classifyIp(String rawIp) {
        if (rawIp == null || rawIp.isBlank()) {
            return IpInfo.invalid();
        }
        String ip = normalizeHost(rawIp);
        if (isDottedIpv4(ip)) {
            int[] octets = parseDottedIpv4(ip);
            if (octets == null) {
                return IpInfo.invalid();
            }
            return new IpInfo(true, 4, ip, isPrivateIpv4(octets), isMetadataIpv4(octets));
        }
        if (ip.contains(":")) {
            byte[] v6 = parseIpv6(ip);
            if (v6 == null) {
                return IpInfo.invalid();
            }
            return classifyIpv6(v6);
        }
        return IpInfo.invalid();
    }

    public static boolean isDottedIpv4(String host) {
        if (host == null || host.isEmpty()) {
            return false;
        }
        String[] parts = host.split("\\.", -1);
        if (parts.length != 4) {
            return false;
        }
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3) {
                return false;
            }
            for (int i = 0; i < part.length(); i++) {
                if (!Character.isDigit(part.charAt(i))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static int[] parseDottedIpv4(String ip) {
        String[] parts = ip.split("\\.", -1);
        int[] out = new int[4];
        for (int i = 0; i < 4; i++) {
            int value;
            try {
                value = Integer.parseInt(parts[i], 10);
            } catch (NumberFormatException e) {
                return null;
            }
            if (value < 0 || value > 255) {
                return null;
            }
            out[i] = value;
        }
        return out;
    }

    public static boolean isNumericHostname(String host) {
        if (host == null || host.isEmpty()) {
            return false;
        }
        String[] parts = host.split("\\.", -1);
        String last = parts[parts.length - 1];
        return last.matches("(?i)^(0x[0-9a-f]+|[0-9]+)$");
    }

    /** WHATWG 风格 IPv4 数值写法解析（十进制整数/十六进制/八进制/简写点分）。 */
    public static String parseIpv4NumericHost(String host) {
        if (host == null || host.isEmpty()) {
            return null;
        }
        String[] parts = host.split("\\.", -1);
        if (parts.length < 1 || parts.length > 4) {
            return null;
        }
        long[] nums = new long[parts.length];
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty()) {
                return null;
            }
            long value;
            try {
                if (part.matches("(?i)^0x[0-9a-f]+$")) {
                    value = Long.parseLong(part.substring(2), 16);
                } else if (part.matches("^0[0-7]+$")) {
                    value = Long.parseLong(part.substring(1), 8);
                } else if (part.matches("^(0|[1-9][0-9]*)$")) {
                    value = Long.parseLong(part, 10);
                } else {
                    return null;
                }
            } catch (NumberFormatException e) {
                return null;
            }
            if (value < 0) {
                return null;
            }
            nums[i] = value;
        }
        for (int i = 0; i < nums.length - 1; i++) {
            if (nums[i] > 255) {
                return null;
            }
        }
        long maxLast = 1L << (8 * (5 - nums.length));
        long last = nums[nums.length - 1];
        if (last >= maxLast) {
            return null;
        }
        long ipv4 = last;
        for (int i = 0; i < nums.length - 1; i++) {
            ipv4 += nums[i] << (8 * (3 - i));
        }
        return ((ipv4 >> 24) & 0xff) + "." + ((ipv4 >> 16) & 0xff) + "." + ((ipv4 >> 8) & 0xff) + "." + (ipv4 & 0xff);
    }

    public static byte[] parseIpv6(String raw) {
        if (raw == null) {
            return null;
        }
        String text = normalizeHost(raw);
        int zone = text.indexOf('%');
        if (zone >= 0) {
            text = text.substring(0, zone);
        }
        if (!text.contains(":")) {
            return null;
        }
        byte[] tailV4 = null;
        int lastColon = text.lastIndexOf(':');
        String tail = lastColon >= 0 ? text.substring(lastColon + 1) : "";
        if (tail.contains(".")) {
            if (!isDottedIpv4(tail)) {
                return null;
            }
            int[] v4 = parseDottedIpv4(tail);
            if (v4 == null) {
                return null;
            }
            tailV4 = new byte[]{(byte) v4[0], (byte) v4[1], (byte) v4[2], (byte) v4[3]};
            text = text.substring(0, lastColon + 1) + "v4";
        }
        String[] halves = text.split("::", -1);
        if (halves.length > 2) {
            return null;
        }
        List<Integer> head = parseIpv6Groups(halves[0]);
        List<Integer> tailGroups = halves.length == 2 ? parseIpv6Groups(halves[1]) : new ArrayList<>();
        if (head == null || tailGroups == null) {
            return null;
        }
        int headCount = (int) head.stream().filter(v -> v != null).count();
        int tailCount = (int) tailGroups.stream().filter(v -> v != null).count();
        int v4Groups = tailV4 == null ? 0 : 2;
        List<Integer> groups = new ArrayList<>();
        if (halves.length == 2) {
            int fill = 8 - headCount - tailCount - v4Groups;
            if (fill < 0) {
                return null;
            }
            for (Integer g : head) {
                if (g != null) {
                    groups.add(g);
                }
            }
            for (int i = 0; i < fill; i++) {
                groups.add(0);
            }
            for (Integer g : tailGroups) {
                if (g != null) {
                    groups.add(g);
                }
            }
        } else {
            for (Integer g : head) {
                if (g != null) {
                    groups.add(g);
                }
            }
        }
        if (tailV4 != null) {
            groups.add(((tailV4[0] & 0xff) << 8) | (tailV4[1] & 0xff));
            groups.add(((tailV4[2] & 0xff) << 8) | (tailV4[3] & 0xff));
        }
        if (groups.size() != 8) {
            return null;
        }
        byte[] bytes = new byte[16];
        for (int i = 0; i < 8; i++) {
            int g = groups.get(i);
            bytes[i * 2] = (byte) ((g >> 8) & 0xff);
            bytes[i * 2 + 1] = (byte) (g & 0xff);
        }
        return bytes;
    }

    private static List<Integer> parseIpv6Groups(String part) {
        List<Integer> out = new ArrayList<>();
        if (part.isEmpty()) {
            return out;
        }
        for (String group : part.split(":", -1)) {
            if ("v4".equals(group)) {
                out.add(null);
                continue;
            }
            if (!group.matches("^[0-9a-fA-F]{1,4}$")) {
                return null;
            }
            out.add(Integer.parseInt(group, 16));
        }
        return out;
    }

    private static IpInfo classifyIpv6(byte[] v6) {
        boolean allZeroPrefix10 = true;
        for (int i = 0; i < 10; i++) {
            if (v6[i] != 0) {
                allZeroPrefix10 = false;
                break;
            }
        }
        boolean v4Mapped = allZeroPrefix10 && (v6[10] & 0xff) == 0xff && (v6[11] & 0xff) == 0xff;
        boolean allZeroPrefix12 = allZeroPrefix10 && v6[10] == 0 && v6[11] == 0;
        boolean allZero = allZeroPrefix12 && v6[12] == 0 && v6[13] == 0 && v6[14] == 0 && v6[15] == 0;
        if (v4Mapped || (allZeroPrefix12 && !allZero)) {
            int[] v4 = {v6[12] & 0xff, v6[13] & 0xff, v6[14] & 0xff, v6[15] & 0xff};
            String mapped = v4[0] + "." + v4[1] + "." + v4[2] + "." + v4[3];
            boolean metadata = isMetadataIpv4(v4);
            boolean priv = isPrivateIpv4(v4);
            return new IpInfo(true, 6, "::ffff:" + mapped, priv, metadata);
        }
        if (allZero) {
            return new IpInfo(true, 6, "::", true, false);
        }
        boolean loopback = allZeroPrefix12 && v6[12] == 0 && v6[13] == 0 && v6[14] == 0 && v6[15] == 1;
        if (loopback) {
            return new IpInfo(true, 6, "::1", true, false);
        }
        int b0 = v6[0] & 0xff;
        int b1 = v6[1] & 0xff;
        boolean ula = (b0 & 0xfe) == 0xfc;
        boolean linkLocal = b0 == 0xfe && (b1 & 0xc0) == 0x80;
        boolean multicast = b0 == 0xff;
        String compact = formatIpv6(v6);
        boolean awsMetadataV6 = (v6[0] & 0xff) == 0xfd && v6[1] == 0 && v6[2] == 0x0e && v6[3] == 0xc2
                && (v6[4] | v6[5] | v6[6] | v6[7] | v6[8] | v6[9] | v6[10] | v6[11] | v6[12] | v6[13]) == 0
                && (v6[14] & 0xff) == 0x02 && (v6[15] & 0xff) == 0x54;
        boolean metadata = linkLocal || awsMetadataV6;
        return new IpInfo(true, 6, compact, ula || linkLocal || multicast, metadata);
    }

    private static String formatIpv6(byte[] b) {
        int[] groups = new int[8];
        for (int i = 0; i < 8; i++) {
            groups[i] = ((b[i * 2] & 0xff) << 8) | (b[i * 2 + 1] & 0xff);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            if (i > 0) {
                sb.append(':');
            }
            sb.append(Integer.toHexString(groups[i]));
        }
        return sb.toString();
    }

    private static boolean isPrivateIpv4(int[] o) {
        int a = o[0];
        int b = o[1];
        if (a == 0) {
            return true;
        }
        if (a == 10) {
            return true;
        }
        if (a == 127) {
            return true;
        }
        if (a == 100 && b >= 64 && b <= 127) {
            return true;
        }
        if (a == 169 && b == 254) {
            return true;
        }
        if (a == 172 && b >= 16 && b <= 31) {
            return true;
        }
        if (a == 192 && b == 168) {
            return true;
        }
        if (a == 192 && b == 0 && (o[2] == 0 || o[2] == 2)) {
            return true;
        }
        if (a == 198 && (b == 18 || b == 19)) {
            return true;
        }
        if (a == 198 && b == 51 && o[2] == 100) {
            return true;
        }
        if (a == 203 && b == 0 && o[2] == 113) {
            return true;
        }
        return a >= 224;
    }

    private static boolean isMetadataIpv4(int[] o) {
        if (o[0] == 169 && o[1] == 254) {
            return true;
        }
        return o[0] == 100 && o[1] == 100 && o[2] == 100 && o[3] == 200;
    }

    private void checkAddressAllowed(IpInfo info, boolean internalAllowed, String host) {
        if (info.metadata()) {
            throw new UrlException(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS,
                    "拒绝访问元数据/链路本地地址: " + host);
        }
        if (info.privateAddress() && settings.isBlockPrivateNetworks() && !internalAllowed) {
            throw new UrlException(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS,
                    "拒绝访问内网/环回/元数据地址: " + host);
        }
    }

    private static String normalizeHost(String host) {
        String h = host == null ? "" : host.trim().toLowerCase(Locale.ROOT);
        if (h.endsWith(".")) {
            h = h.substring(0, h.length() - 1);
        }
        if (h.startsWith("[") && h.endsWith("]")) {
            h = h.substring(1, h.length() - 1);
        }
        return h;
    }

    private static boolean hostMatchesList(String host, List<String> entries) {
        if (entries == null || entries.isEmpty()) {
            return false;
        }
        for (String raw : entries) {
            String entry = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
            if (entry.isEmpty()) {
                continue;
            }
            if (entry.startsWith("*.")) {
                entry = entry.substring(2);
            }
            if (host.equals(entry) || host.endsWith("." + entry)) {
                return true;
            }
        }
        return false;
    }

    private static List<String> systemResolve(String host) throws UnknownHostException {
        InetAddress[] all = InetAddress.getAllByName(host);
        List<String> out = new ArrayList<>(all.length);
        for (InetAddress address : all) {
            out.add(address.getHostAddress());
        }
        return out;
    }

    /** 审计脱敏：仅保留 scheme://host[:port]/path（丢弃 query/fragment/userinfo），截断 200。 */
    public static String sanitizeUrlForAudit(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            URL url = new URL(raw.trim());
            String path = url.getPath() == null || url.getPath().isEmpty() ? "/" : url.getPath();
            String out = url.getProtocol() + "://" + url.getHost() + (url.getPort() > 0 ? ":" + url.getPort() : "") + path;
            return out.length() > 200 ? out.substring(0, 200) : out;
        } catch (Exception e) {
            return raw.length() > 120 ? raw.substring(0, 120) : raw;
        }
    }

    public static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest((value == null ? "" : value).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return "unavailable";
        }
    }
}
