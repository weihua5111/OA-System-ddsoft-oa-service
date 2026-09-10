package org.flowengine.filemanager.application.filemanager.preview;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.config.KkFileViewProperties;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * kkFileView预览服务
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：通过HTTP API调用kkFileView服务进行文件预览
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KkFileViewService {

    private final KkFileViewProperties properties;
    /** 注入带超时配置的 RestTemplate Bean */
    private final RestTemplate restTemplate;

    /**
     * 生成预览URL
     * 
     * @param fileUrl 文件URL
     * @return 预览URL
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
     * 
     * @param fileSuffix 文件后缀
     * @return 是否支持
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
     * 检查kkFileView服务是否可用
     * 
     * @return 是否可用
     */
    public boolean isServiceAvailable() {
        if (!properties.isEnabled()) {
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
            return response.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            log.warn("kkFileView服务不可用: {}", e.getMessage());
            return false;
        }
    }
}
