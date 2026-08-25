package org.flowengine.filemanager.application.filemanager.service.office;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeEditorConfigDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeEditorOpenDTO;
import org.flowengine.filemanager.config.OnlyOfficeProperties;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 20260405-OnlyOffice 配置构建器
 * 负责构建 OnlyOffice 所需的配置结构
 */
@Slf4j
@Service
public class OnlyOfficeConfigBuilder {
    
    private final OnlyOfficeProperties properties;
    private final OnlyOfficeService onlyOfficeService;
    private final OnlyOfficeUtil onlyOfficeUtil;

    public OnlyOfficeConfigBuilder(OnlyOfficeProperties properties,
                                OnlyOfficeService onlyOfficeService,
                                OnlyOfficeUtil onlyOfficeUtil) {
        this.properties = properties;
        this.onlyOfficeService = onlyOfficeService;
        this.onlyOfficeUtil = onlyOfficeUtil;
    }

    /**
     * 构建编辑器配置
     */
    public OfficeEditorConfigDTO buildConfig(OfficeEditorOpenDTO request, Long userId, String userName) {
        // 确定编辑模式
        String mode = determineMode(request.getMode(), request.getFileExtension());
        String type = cn.hutool.core.util.StrUtil.blankToDefault(request.getType(), "desktop");

        // 生成文档Key
        String documentKey = generateDocumentKey(request.getFileId(), request.getVersionNum(), mode);

        // 获取文件扩展名
        String extension = request.getFileExtension();
        if (StrUtil.isBlank(extension) && StrUtil.isNotBlank(request.getFileName())) {
            extension = getExtensionFromFileName(request.getFileName());
        }

        // 判断文档类型
        String documentType = getDocumentType(extension);

        // 构建下载URL
        String downloadUrl = buildDownloadUrl(request.getDownUrl(), request.getFileUrl(), userId);

        // 构建回调URL
        String callbackUrl = buildCallbackUrl(documentKey, request.getFileId(), request.getFileName(), extension);

        // 构建文档对象
        OfficeEditorConfigDTO.DocumentDTO document = OfficeEditorConfigDTO.DocumentDTO.builder()
                .key(documentKey)
                .title(request.getFileName())
                .fileType(extension != null ? extension.replace(".", "") : "")
                .url(downloadUrl)
                .fileInfo(buildFileInfo(request.getFileUrl()))
                .build();

        // 构建用户信息
        OfficeEditorConfigDTO.UserDTO user = OfficeEditorConfigDTO.UserDTO.builder()
                .id(String.valueOf(userId))
                .name(userName)
                .build();

        // 构建编辑器配置
        OfficeEditorConfigDTO.EditorConfigDTO editorConfig = OfficeEditorConfigDTO.EditorConfigDTO.builder()
                .mode(mode)
                .user(user)
                .callbackUrl(callbackUrl)
                .customization(buildCustomization())
                .lang("zh-CN")
                .build();

        // 构建完整配置
        OfficeEditorConfigDTO config = OfficeEditorConfigDTO.builder()
                .type(type)
                .documentType(documentType)
                .document(document)
                .editorConfig(editorConfig)
                .build();

        // 如果启用了JWT，生成Token
        if (onlyOfficeUtil.isTokenEnabled()) {
            Map<String, Object> tokenClaims = new HashMap<>();
            tokenClaims.put("type", type);
            tokenClaims.put("documentType", documentType);
            tokenClaims.put("key", documentKey);
            tokenClaims.put("documentUrl", downloadUrl);
            String token = onlyOfficeUtil.createToken(tokenClaims);
            config.setToken(token);
        }

        // 缓存文件URL映射
        onlyOfficeService.addFileUrl(documentKey, request.getFileUrl());
        if ("edit".equals(mode)) {
            onlyOfficeService.addFileKey(Long.parseLong(request.getFileId()), documentKey);
        }

        log.info("构建OnlyOffice配置成功: fileId={}, documentKey={}, mode={}", request.getFileId(), documentKey, mode);
        return config;
    }

    /**
     * 确定编辑模式
     */
    private String determineMode(String requestedMode, String extension) {
        if ("edit".equals(requestedMode)) {
            // 检查文件类型是否支持编辑
            if (properties.isEditable(extension)) {
                return "edit";
            }
        }
        return "view";
    }

    /**
     * 生成文档Key
     */
    private String generateDocumentKey(String fileId, Integer versionNum, String mode) {
        String prefix = "edit".equals(mode) ? "edit_" : "view_";
        versionNum = versionNum != null ? versionNum : 0;
        return onlyOfficeService.generateDocumentKey(Long.parseLong(fileId), versionNum, prefix);
    }

    /**
     * 获取文件扩展名
     */
    private String getExtensionFromFileName(String fileName) {
        if (StrUtil.isBlank(fileName)) return "";
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot > 0) {
            return fileName.substring(lastDot);
        }
        return "";
    }

    /**
     * 判断文档类型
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
    private String buildDownloadUrl(String downUrl, String fileUrl, Long userId) {
        String baseUrl;
        if (StrUtil.isNotBlank(properties.getFileDownloadUrl())) {
            baseUrl = properties.getFileDownloadUrl();
        } else if (StrUtil.isNotBlank(downUrl)) {
            baseUrl = downUrl;
        } else {
            baseUrl = fileUrl;
        }

        if (baseUrl.indexOf("?") == -1) {
            baseUrl += "?";
        } else {
            baseUrl += "&";
        }
        baseUrl += "authType=2"; // 2表示编辑权限
        baseUrl += "&userId=" + userId;
        return baseUrl;
    }

    /**
     * 构建回调URL
     */
    private String buildCallbackUrl(String documentKey, String fileId, String fileName, String fileType) {
        return onlyOfficeUtil.buildCallbackUrl(documentKey, fileId, fileName, fileType);
    }

    /**
     * 构建文件信息
     */
    private OfficeEditorConfigDTO.FileInfoDTO buildFileInfo(String fileUrl) {
        if (StrUtil.isBlank(fileUrl)) return null;

        Instant now = Instant.now();
        ZoneId zoneId = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zoneId);

        return OfficeEditorConfigDTO.FileInfoDTO.builder()
                .created(now.toEpochMilli())
                .modified(now.toEpochMilli())
                .folder(today.format(DateTimeFormatter.ofPattern("yyyy/MM/dd")))
                .build();
    }

    /**
     * 构建自定义配置
     */
    private OfficeEditorConfigDTO.CustomizationDTO buildCustomization() {
        return OfficeEditorConfigDTO.CustomizationDTO.builder()
                .forcesave(true) // 启用强制保存
                .recent(true) // 显示最近文件
                .chat(true) // 显示聊天
                .feedback(true) // 显示反馈
                .goback(OfficeEditorConfigDTO.GobackDTO.builder()
                        .url("/file/list")
                        .build())
                .build();
    }
}
