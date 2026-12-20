package org.flowengine.filemanager.application.filemanager.preview;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.config.KkFileViewProperties;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.net.InetAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * kkFileView预览服务
 *
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：通过HTTP API调用kkFileView；可用性由后台缓存，避免每次预览都探活。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KkFileViewService {

    /** 可用时缓存较长；不可用时也缓存，避免 kk 未启动时反复探测 */
    private static final long TTL_OK_MS = 5 * 60_000L;
    private static final long TTL_BAD_MS = 2 * 60_000L;

    /**
     * 探活超时。kk 是本机/内网服务，正常应答在毫秒级；
     * 2s 足够覆盖它启动中的慢应答，又能保证请求线程最多被占住 2s——
     * 慢日志实测无超时探活把 /file/preview/status/kk 拖到 5.8s，前端等到 78s 超时。
     */
    private static final int PROBE_CONNECT_TIMEOUT_MS = 2_000;
    private static final int PROBE_READ_TIMEOUT_MS = 2_000;

    private final KkFileViewProperties properties;

    /**
     * 探活专用客户端。不能用全局 restTemplate Bean：它没有配置任何超时
     * （HttpClientConfig 只写了 new RestTemplate()），kk 不可达时会一直挂到 TCP 超时。
     */
    private final RestTemplate probeRestTemplate = createProbeRestTemplate();

    /** 探活在途标记：缓存过期瞬间只放一个请求去探测，其余并发请求不再各等一次超时 */
    private final AtomicBoolean refreshing = new AtomicBoolean();

    private volatile Boolean cachedAvailable;
    private volatile long cacheExpireAt;
    private volatile String lastMessage = "";

    private static RestTemplate createProbeRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(PROBE_CONNECT_TIMEOUT_MS);
        factory.setReadTimeout(PROBE_READ_TIMEOUT_MS);
        return new RestTemplate(factory);
    }

    /**
     * 生成预览URL
     *
     * <p>kkFileView 会按 url 参数服务端取文件，因此这里先收口来源：
     * 只接受本地路径或显式白名单主机，不依赖 kkFileView 侧的 trust.host。
     */
    public String generatePreviewUrl(String fileUrl) {
        if (!properties.isEnabled()) {
            log.warn("kkFileView未启用");
            return null;
        }
        if (!isAllowedSource(fileUrl)) {
            log.warn("预览源未通过白名单校验，已拒绝生成kkFileView预览URL");
            return null;
        }

        try {
            String serverUrl = properties.getServerUrl();
            String encodedUrl = URLEncoder.encode(fileUrl.trim(), StandardCharsets.UTF_8);
            log.info("生成kkFileView预览URL: server={}", serverUrl);
            return serverUrl + "/onlinePreview?url=" + encodedUrl;
        } catch (Exception e) {
            log.error("生成kkFileView预览URL失败", e);
            return null;
        }
    }

    /**
     * 校验交给 kkFileView 的 url 参数：无协议的本地路径，或白名单内的 http(s) 主机。
     */
    boolean isAllowedSource(String source) {
        if (source == null || source.isBlank()) {
            return false;
        }
        String value = source.trim();
        if (value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0) {
            return false;
        }
        // Windows 盘符路径与相对路径都没有 scheme，统一视为本地文件
        if (!value.contains("://")) {
            return isAllowedLocalPath(value);
        }

        URI uri;
        try {
            uri = URI.create(value);
        } catch (IllegalArgumentException e) {
            return false;
        }
        String scheme = uri.getScheme();
        if (scheme == null
                || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
            return false;
        }
        String host = uri.getHost();
        if (host == null || host.isBlank() || !isWhitelistedHost(host)) {
            return false;
        }
        return properties.isAllowInternalHosts() || !isInternalHost(host);
    }

    private boolean isWhitelistedHost(String host) {
        List<String> allowed = properties.getAllowedHosts();
        if (allowed == null) {
            return false;
        }
        String target = host.toLowerCase(Locale.ROOT);
        return allowed.stream()
                .filter(item -> item != null && !item.isBlank())
                .anyMatch(item -> target.equals(item.trim().toLowerCase(Locale.ROOT)));
    }

    private boolean isAllowedLocalPath(String path) {
        List<String> roots = properties.getAllowedLocalRoots();
        if (roots == null || roots.isEmpty()) {
            return true;
        }
        try {
            Path candidate = Path.of(path).toAbsolutePath().normalize();
            return roots.stream()
                    .filter(item -> item != null && !item.isBlank())
                    .map(item -> Path.of(item.trim()).toAbsolutePath().normalize())
                    .anyMatch(candidate::startsWith);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private boolean isInternalHost(String host) {
        String lower = host.toLowerCase(Locale.ROOT);
        if ("localhost".equals(lower) || lower.endsWith(".localhost") || "::1".equals(lower)) {
            return true;
        }
        try {
            InetAddress address = InetAddress.getByName(host);
            return address.isLoopbackAddress() || address.isSiteLocalAddress()
                    || address.isLinkLocalAddress() || address.isAnyLocalAddress();
        } catch (Exception e) {
            // 解析失败无法确认是公网主机，按拒绝处理
            return true;
        }
    }

    /**
     * 检查文件是否支持预览
     */
    public boolean isPreviewSupported(String fileSuffix) {
        if (!properties.isEnabled() || fileSuffix == null || fileSuffix.isEmpty()) {
            return false;
        }
        java.util.List<String> formats = properties.getSupportedFormats();
        if (formats == null || formats.isEmpty()) {
            return false;
        }
        return formats.contains(fileSuffix.toLowerCase());
    }

    /**
     * 检查kkFileView服务是否可用（带缓存；未启动时不会每次打端口）
     */
    public boolean isServiceAvailable() {
        if (!properties.isEnabled()) {
            cachedAvailable = false;
            lastMessage = "kkFileView未启用";
            return false;
        }

        long now = System.currentTimeMillis();
        if (cachedAvailable != null && now < cacheExpireAt) {
            return cachedAvailable;
        }
        // 缓存已过期：只放一个请求去探活。并发请求直接用上一份结果，
        // 否则过期瞬间 N 个请求会各自同步等一次探活超时。
        if (!refreshing.compareAndSet(false, true)) {
            return cachedAvailable != null && cachedAvailable;
        }
        try {
            return refreshAvailability();
        } finally {
            refreshing.set(false);
        }
    }

    /**
     * 主动刷新并写入缓存（启动检查 / 状态接口可调用）
     */
    public boolean refreshAvailability() {
        if (!properties.isEnabled()) {
            setCache(false, TTL_BAD_MS, "kkFileView未启用");
            return false;
        }

        try {
            String serverUrl = properties.getServerUrl();
            ResponseEntity<String> response = probeRestTemplate.exchange(
                serverUrl + "/index",
                HttpMethod.GET,
                null,
                String.class
            );
            boolean ok = response.getStatusCode().is2xxSuccessful();
            setCache(ok, ok ? TTL_OK_MS : TTL_BAD_MS, ok ? "ok" : "HTTP " + response.getStatusCode());
            return ok;
        } catch (Exception e) {
            log.warn("kkFileView服务不可用: {}", e.getMessage());
            setCache(false, TTL_BAD_MS, e.getMessage());
            return false;
        }
    }

    /**
     * 供前端查询：后台已知的 kk 状态 + 在线预览大小上限
     */
    public Map<String, Object> getStatusSnapshot() {
        boolean enabled = properties.isEnabled();
        boolean available = enabled && isServiceAvailable();
        long maxPreview = properties.getPreview() != null ? properties.getPreview().getMaxFileSize() : 0L;

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("enabled", enabled);
        map.put("available", available);
        map.put("serverUrl", properties.getServerUrl());
        map.put("maxFileSize", maxPreview);
        map.put("message", lastMessage == null ? "" : lastMessage);
        map.put("cached", cachedAvailable != null && System.currentTimeMillis() < cacheExpireAt);
        map.put("expireAt", cacheExpireAt);
        return map;
    }

    private void setCache(boolean available, long ttlMs, String message) {
        cachedAvailable = available;
        cacheExpireAt = System.currentTimeMillis() + ttlMs;
        lastMessage = message == null ? "" : message;
    }
}
