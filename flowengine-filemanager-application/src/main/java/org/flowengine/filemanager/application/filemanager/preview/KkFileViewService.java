package org.flowengine.filemanager.application.filemanager.preview;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.config.KkFileViewProperties;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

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

    private final KkFileViewProperties properties;
    /** 注入带超时配置的 RestTemplate Bean */
    private final RestTemplate restTemplate;

    private volatile Boolean cachedAvailable;
    private volatile long cacheExpireAt;
    private volatile String lastMessage = "";

    /**
     * 生成预览URL
     */
    public String generatePreviewUrl(String fileUrl) {
        if (!properties.isEnabled()) {
            log.warn("kkFileView未启用");
            return null;
        }

        try {
            String serverUrl = properties.getServerUrl();
            String encodedUrl = URLEncoder.encode(fileUrl, StandardCharsets.UTF_8);
            String previewUrl = serverUrl + "/onlinePreview?url=" + encodedUrl;
            log.info("生成kkFileView预览URL: {}", previewUrl);
            return previewUrl;
        } catch (Exception e) {
            log.error("生成kkFileView预览URL失败: fileUrl={}", fileUrl, e);
            return null;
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
        return refreshAvailability();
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
            ResponseEntity<String> response = restTemplate.exchange(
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
