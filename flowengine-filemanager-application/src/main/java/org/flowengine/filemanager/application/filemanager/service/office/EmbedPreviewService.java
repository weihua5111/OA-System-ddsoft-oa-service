package org.flowengine.filemanager.application.filemanager.service.office;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.dto.office.EmbedPreviewDTO.*;
import org.flowengine.filemanager.config.OnlyOfficeProperties;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileRecord;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecordRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SsrfGuard;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 20260405-嵌入预览服务
 * 方案二：嵌入预览模式
 * 提供iframe嵌入、弹窗预览、全屏预览等功能
 */
@Slf4j
@Service
public class EmbedPreviewService {
    
    private final OnlyOfficeProperties properties;
    private final OnlyOfficeService onlyOfficeService;
    private final OnlyOfficeConfigBuilder configBuilder;
    private final FileRecordRepository fileRecordRepository;

    public EmbedPreviewService(OnlyOfficeProperties properties,
                             OnlyOfficeService onlyOfficeService,
                             OnlyOfficeConfigBuilder configBuilder,
                             FileRecordRepository fileRecordRepository) {
        this.properties = properties;
        this.onlyOfficeService = onlyOfficeService;
        this.configBuilder = configBuilder;
        this.fileRecordRepository = fileRecordRepository;
    }

    /**
     * 构建嵌入预览配置
     */
    public EmbedPreviewConfigDTO buildPreviewConfig(EmbedPreviewRequestDTO request) {
        String apiUrl = properties.getApiUrl();
        if (StrUtil.isBlank(apiUrl)) {
            throw new ServiceException("OnlyOffice API地址未配置");
        }

        // 生成文档Key
        String documentKey = generateDocumentKey(request);

        // 判断文档类型
        String documentType = getDocumentType(request.getFileExtension());

        // 构建下载URL
        String downloadUrl = buildDownloadUrl(request);

        // 构建各种预览URL
        String embedUrl = buildEmbedUrl(apiUrl, request, documentKey);
        String popupUrl = buildPopupUrl(apiUrl, request, documentKey);
        String fullscreenUrl = buildFullscreenUrl(apiUrl, request, documentKey);

        // 缓存文件URL
        onlyOfficeService.addFileUrl(documentKey, request.getFileUrl());

        // 构建JWT Token
        String token = createJwtToken(request, documentKey);

        // 构建用户信息
        UserInfoDTO user = UserInfoDTO.builder()
                .id(String.valueOf(request.getUserId()))
                .name(request.getUserName())
                .build();

        // 构建自定义配置
        CustomizationDTO customization = CustomizationDTO.builder()
                .forcesave(true)
                .recent(true)
                .chat(true)
                .feedback(true)
                .toolbarDocked("top")
                .gobackUrl("/file/list")
                .build();

        // 构建完整配置
        return EmbedPreviewConfigDTO.builder()
                .documentServerUrl(apiUrl)
                .documentKey(documentKey)
                .documentTitle(request.getFileName())
                .documentType(documentType)
                .fileType(StrUtil.isNotBlank(request.getFileExtension()) ? 
                        request.getFileExtension().replace(".", "") : "")
                .documentUrl(downloadUrl)
                .mode(request.getMode())
                .token(token)
                .previewType(request.getPreviewType())
                .embedUrl(embedUrl)
                .popupUrl(popupUrl)
                .fullscreenUrl(fullscreenUrl)
                .callbackUrl(properties.getCallbackUrl())
                .user(user)
                .customization(customization)
                .build();
    }

    /**
     * 获取嵌入预览URL
     */
    public String getEmbedUrl(EmbedPreviewRequestDTO request) {
        String apiUrl = properties.getApiUrl();
        if (StrUtil.isBlank(apiUrl)) {
            throw new ServiceException("OnlyOffice API地址未配置");
        }

        String documentKey = generateDocumentKey(request);
        return buildEmbedUrl(apiUrl, request, documentKey);
    }

    /**
     * 获取弹窗预览URL
     */
    public String getPopupUrl(EmbedPreviewRequestDTO request) {
        String apiUrl = properties.getApiUrl();
        if (StrUtil.isBlank(apiUrl)) {
            throw new ServiceException("OnlyOffice API地址未配置");
        }

        String documentKey = generateDocumentKey(request);
        return buildPopupUrl(apiUrl, request, documentKey);
    }

    /**
     * 获取全屏预览URL
     */
    public String getFullscreenUrl(EmbedPreviewRequestDTO request) {
        String apiUrl = properties.getApiUrl();
        if (StrUtil.isBlank(apiUrl)) {
            throw new ServiceException("OnlyOffice API地址未配置");
        }

        String documentKey = generateDocumentKey(request);
        return buildFullscreenUrl(apiUrl, request, documentKey);
    }

    /**
     * 构建只读预览配置
     */
    public EmbedPreviewConfigDTO buildViewOnlyConfig(Long fileId, Long userId, String userName) {
        Optional<FileRecord> fileOpt = fileRecordRepository.findById(fileId);
        if (fileOpt.isEmpty()) {
            throw new ServiceException("文件不存在: " + fileId);
        }

        FileRecord file = fileOpt.get();

        EmbedPreviewRequestDTO request = EmbedPreviewRequestDTO.builder()
                .fileId(fileId)
                .fileName(file.getFileName())
                .fileExtension(cn.hutool.core.io.FileUtil.extName(file.getFileName()))
                .mode("view")
                .previewType("iframe")
                .userId(userId)
                .userName(userName)
                .build();

        return buildPreviewConfig(request);
    }

    /**
     * 批量构建嵌入预览配置
     */
    public BatchEmbedPreviewResponseDTO buildBatchPreviewConfig(BatchEmbedPreviewRequestDTO request,
            Long userId, String userName) {
        List<EmbedPreviewConfigDTO> configs = new ArrayList<>();
        List<Long> failedFileIds = new ArrayList<>();

        for (Long fileId : request.getFileIds()) {
            try {
                Optional<FileRecord> fileOpt = fileRecordRepository.findById(fileId);
                if (fileOpt.isEmpty()) {
                    failedFileIds.add(fileId);
                    continue;
                }

                FileRecord file = fileOpt.get();

                EmbedPreviewRequestDTO previewRequest = EmbedPreviewRequestDTO.builder()
                        .fileId(fileId)
                        .fileName(file.getFileName())
                        .fileExtension(cn.hutool.core.io.FileUtil.extName(file.getFileName()))
                        .mode(request.getMode())
                        .previewType("iframe")
                        .userId(userId)
                        .userName(userName)
                        .build();

                configs.add(buildPreviewConfig(previewRequest));

            } catch (Exception e) {
                log.error("构建预览配置失败: fileId={}", fileId, e);
                failedFileIds.add(fileId);
            }
        }

        return BatchEmbedPreviewResponseDTO.builder()
                .configs(configs)
                .failedFileIds(failedFileIds)
                .build();
    }

    /**
     * 生成文档唯一标识Key
     */
    private String generateDocumentKey(EmbedPreviewRequestDTO request) {
        String prefix = "preview_";
        String fileId = request.getFileId() != null ? String.valueOf(request.getFileId()) : "unknown";
        return prefix + fileId + "_" + IdUtil.fastSimpleUUID();
    }

    /**
     * 获取文档类型
     */
    private String getDocumentType(String extension) {
        if (StrUtil.isBlank(extension)) return "text";
        String ext = extension.toLowerCase().replace(".", "");

        Set<String> textExtensions = Set.of("doc", "docx", "docm", "dot", "dotm", "dotx", "rtf", "odt", "txt", "html", "htm", "epub");
        Set<String> spreadsheetExtensions = Set.of("xls", "xlsx", "xlsm", "xlt", "xltm", "xltx", "csv", "ods", "fods");
        Set<String> presentationExtensions = Set.of("ppt", "pptx", "pptm", "pps", "ppsx", "odp", "fodp");

        if (textExtensions.contains(ext)) {
            return "text";
        }
        if (spreadsheetExtensions.contains(ext)) {
            return "spreadsheet";
        }
        if (presentationExtensions.contains(ext)) {
            return "presentation";
        }
        return "text";
    }

    /**
     * 构建下载URL
     */
    private String buildDownloadUrl(EmbedPreviewRequestDTO request) {
        if (StrUtil.isNotBlank(properties.getFileDownloadUrl())) {
            return properties.getFileDownloadUrl() + "?authType=1&userId=" + request.getUserId();
        }
        // 安全加固（20261113 审计 P1-12）：未配置 file-download-url 时回退用户 fileUrl，
        // 该地址会被 DS 回源抓取，过通用 SSRF 守卫防任意地址探测。
        String fileUrl = request.getFileUrl();
        if (StrUtil.isNotBlank(fileUrl)) {
            SsrfGuard.assertUrlAllowed(fileUrl);
        }
        return fileUrl;
    }

    /**
     * 构建嵌入URL
     */
    private String buildEmbedUrl(String apiUrl, EmbedPreviewRequestDTO request, String documentKey) {
        // 嵌入模式URL
        return apiUrl + "/we/web-apps/apps/documenteditor/main/"
                + "?lang=zh-CN"
                + "&mode=embedded"
                + "&frameParams=disabled"
                + "&documentKey=" + documentKey
                + "&fileType=" + (StrUtil.isNotBlank(request.getFileExtension()) ? 
                        request.getFileExtension().replace(".", "") : "docx")
                + "&callbackUrl=" + (properties.getCallbackUrl() != null ? 
                        java.net.URLEncoder.encode(properties.getCallbackUrl()) : "");
    }

    /**
     * 构建弹窗URL
     */
    private String buildPopupUrl(String apiUrl, EmbedPreviewRequestDTO request, String documentKey) {
        // 弹窗模式 - 使用新的标签页打开
        return apiUrl + "/we/web-apps/apps/documenteditor/main/"
                + "?lang=zh-CN"
                + "&mode=view"
                + "&frameParams=enabled"
                + "&documentKey=" + documentKey
                + "&fileType=" + (StrUtil.isNotBlank(request.getFileExtension()) ? 
                        request.getFileExtension().replace(".", "") : "docx");
    }

    /**
     * 构建全屏URL
     */
    private String buildFullscreenUrl(String apiUrl, EmbedPreviewRequestDTO request, String documentKey) {
        // 全屏模式
        return apiUrl + "/we/web-apps/apps/documenteditor/main/"
                + "?lang=zh-CN"
                + "&mode=view"
                + "&frameParams=disabled"
                + "&documentKey=" + documentKey
                + "&fileType=" + (StrUtil.isNotBlank(request.getFileExtension()) ? 
                        request.getFileExtension().replace(".", "") : "docx")
                + "&fullscreen=true";
    }

    /**
     * 创建JWT Token
     */
    private String createJwtToken(EmbedPreviewRequestDTO request, String documentKey) {
        if (StrUtil.isBlank(properties.getJwtSecret())) {
            return null;
        }

        Map<String, Object> claims = new HashMap<>();
        claims.put("documentKey", documentKey);
        claims.put("fileUrl", request.getFileUrl());
        claims.put("userId", request.getUserId());
        claims.put("mode", request.getMode());

        return onlyOfficeService.createJwtToken(claims);
    }
}