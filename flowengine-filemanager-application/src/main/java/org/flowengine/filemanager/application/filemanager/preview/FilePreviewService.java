package org.flowengine.filemanager.application.filemanager.preview;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.config.KkFileViewProperties;
import org.flowengine.filemanager.application.filemanager.service.FeFileAuthShareService;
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
    private final FeFileAuthShareService authShareService;
    private final KkFileViewProperties properties;

    /**
     * 获取文件预览URL
     * 
     * @param fileId 文件ID
     * @return 预览结果
     */
    public PreviewResult getPreviewUrl(Long fileId) {
        // 0. 可见性校验：仅文件所有者、显式授权用户或有效分享对象可预览（R2-G 中危 IDOR）
        String currentUserId = LoginHelper.getUserIdStr();
        if (!authShareService.canDownload(fileId, currentUserId)) {
            log.warn("无权预览文件: fileId={}, userId={}", fileId, currentUserId);
            return PreviewResult.fail("无权预览该文件");
        }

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

        // 2. 检查物理文件是否存在
        java.io.File physicalFile = new java.io.File(fileHref);
        if (!physicalFile.exists()) {
            log.warn("物理文件不存在: fileId={}, fileHref={}", fileId, fileHref);
            FallbackConfig config = new FallbackConfig();
            config.setMode("download");
            config.setPreviewType("none");
            Map<String, Object> options = new HashMap<>();
            options.put("fileUrl", fileHref);
            options.put("reason", "物理文件不存在");
            config.setOptions(options);
            return PreviewResult.fallback(config);
        }

        // 3. 超过在线预览大小上限：只下载，不走 kk / 前端在线渲染（避免卡顿与带宽浪费）
        long maxPreview = properties.getPreview().getMaxFileSize();
        if (fileSize != null && maxPreview > 0 && fileSize > maxPreview) {
            log.info("文件过大，跳过在线预览: fileId={}, size={}, limit={}", fileId, fileSize, maxPreview);
            FallbackConfig config = new FallbackConfig();
            config.setMode("download");
            config.setPreviewType("none");
            Map<String, Object> options = new HashMap<>();
            options.put("fileUrl", fileHref);
            options.put("fileSize", fileSize);
            options.put("maxFileSize", maxPreview);
            options.put("reason", "文件过大（超过在线预览限制 "
                + formatSize(maxPreview) + "），请下载后查看");
            config.setOptions(options);
            return PreviewResult.fallback(config);
        }

        // 4. 所有文件都尝试使用kkFileView预览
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

        // 5. 兜底方案：使用前端预览
        log.info("kkFileView不可用，使用前端预览: fileId={}", fileId);
        return getFallbackConfig(fileId);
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
            // 如果获取兜底配置失败，返回下载
            var file = fileManagerRepository.findById(fileId);
            if (file.isPresent()) {
                FallbackConfig downloadConfig = new FallbackConfig();
                downloadConfig.setMode("download");
                downloadConfig.setPreviewType("none");
                Map<String, Object> options = new HashMap<>();
                options.put("fileUrl", file.get().getFileHref());
                options.put("reason", "预览服务不可用");
                downloadConfig.setOptions(options);
                return PreviewResult.fallback(downloadConfig);
            }
            return PreviewResult.fail("预览不可用");
        }
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + "B";
        if (bytes < 1024 * 1024) return String.format("%.0fKB", bytes / 1024.0);
        return String.format("%.0fMB", bytes / (1024.0 * 1024.0));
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
