package org.flowengine.filemanager.application.filemanager.preview;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.config.KkFileViewProperties;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 文件预览服务
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：统一文件预览入口，优先使用kkFileView，失败时使用前端兜底
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FilePreviewService {

    private final KkFileViewService kkFileViewService;
    private final PreviewFallbackService previewFallbackService;
    private final FileManagerRepository fileManagerRepository;
    private final KkFileViewProperties properties;

    /**
     * 获取文件预览URL
     * 
     * @param fileId 文件ID
     * @return 预览结果
     */
    public PreviewResult getPreviewUrl(Long fileId) {
        // 1. 查询文件信息
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            log.warn("文件不存在: fileId={}", fileId);
            return PreviewResult.fail("文件不存在");
        }

        var fileLibrary = file.get();
        String fileSuffix = fileLibrary.getFileSuffix();
        String fileHref = fileLibrary.getFileHref();
        Long fileSize = fileLibrary.getFileSize();

        // 2. 检查文件大小，超过限制返回下载
        if (fileSize != null && fileSize > properties.getPreview().getMaxFileSize()) {
            log.info("文件过大超过预览限制: fileId={}, size={}", fileId, fileSize);
            FallbackConfig config = new FallbackConfig();
            config.setMode("download");
            config.setPreviewType("none");
            Map<String, Object> options = new HashMap<>();
            options.put("fileUrl", fileHref);
            options.put("reason", "文件过大超过预览限制");
            config.setOptions(options);
            return PreviewResult.fallback(config);
        }

        // 3. 所有文件都尝试使用kkFileView预览
        if (properties.isEnabled() && kkFileViewService.isServiceAvailable()) {
            try {
                String previewUrl = kkFileViewService.generatePreviewUrl(fileHref);
                if (previewUrl != null) {
                    log.info("kkFileView预览成功: fileId={}", fileId);
                    return PreviewResult.success(previewUrl, "kkfileview");
                }
            } catch (Exception e) {
                log.warn("kkFileView预览失败: fileId={}", fileId, e);
            }
        }

        // 4. 兜底方案：返回下载
        log.info("kkFileView不可用，返回下载: fileId={}", fileId);
        FallbackConfig config = new FallbackConfig();
        config.setMode("download");
        config.setPreviewType("none");
        Map<String, Object> options = new HashMap<>();
        options.put("fileUrl", fileHref);
        options.put("reason", "预览服务不可用");
        config.setOptions(options);
        return PreviewResult.fallback(config);
    }

    /**
     * 获取前端兜底配置
     * 
     * @param fileId 文件ID
     * @return 兜底配置
     */
    private PreviewResult getFallbackConfig(Long fileId) {
        try {
            FallbackConfig config = previewFallbackService.getFallbackConfig(fileId);
            return PreviewResult.fallback(config);
        } catch (Exception e) {
            log.error("获取兜底配置失败: fileId={}", fileId, e);
            return PreviewResult.fail("预览不可用");
        }
    }

    /**
     * 预览结果
     */
    public static class PreviewResult {
        private boolean success;
        private String url;
        private String type;
        private String message;
        private FallbackConfig fallbackConfig;

        public static PreviewResult success(String url, String type) {
            PreviewResult result = new PreviewResult();
            result.success = true;
            result.url = url;
            result.type = type;
            return result;
        }

        public static PreviewResult fail(String message) {
            PreviewResult result = new PreviewResult();
            result.success = false;
            result.message = message;
            return result;
        }

        public static PreviewResult fallback(FallbackConfig config) {
            PreviewResult result = new PreviewResult();
            result.success = true;
            result.type = "fallback";
            result.fallbackConfig = config;
            return result;
        }

        public boolean isSuccess() { return success; }
        public String getUrl() { return url; }
        public String getType() { return type; }
        public String getMessage() { return message; }
        public FallbackConfig getFallbackConfig() { return fallbackConfig; }
    }

    /**
     * 兜底配置
     */
    public static class FallbackConfig {
        private String mode;
        private String previewType;
        private Map<String, Object> options;

        public String getMode() { return mode; }
        public void setMode(String mode) { this.mode = mode; }
        public String getPreviewType() { return previewType; }
        public void setPreviewType(String previewType) { this.previewType = previewType; }
        public Map<String, Object> getOptions() { return options; }
        public void setOptions(Map<String, Object> options) { this.options = options; }
    }
}
