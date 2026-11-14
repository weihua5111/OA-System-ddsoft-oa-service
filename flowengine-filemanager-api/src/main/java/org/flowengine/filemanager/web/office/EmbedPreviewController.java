package org.flowengine.filemanager.web.office;

import cn.hutool.core.util.StrUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.dto.office.EmbedPreviewDTO.*;
import org.flowengine.filemanager.application.filemanager.service.office.EmbedPreviewService;
import org.flowengine.filemanager.application.filemanager.service.office.OfficeDocumentFileService;
import org.flowengine.filemanager.config.OnlyOfficeProperties;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 20260405-嵌入预览控制器
 * 方案二：嵌入预览模式
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/office/embed")
@Tag(name = "嵌入预览服务", description = "Office文档嵌入预览相关接口")
public class EmbedPreviewController {

    private final EmbedPreviewService embedPreviewService;
    private final OnlyOfficeProperties properties;
    /** 20261114-chenweihua：生成 OnlyOffice 回源签名地址 */
    private final OfficeDocumentFileService officeDocumentFileService;

    public EmbedPreviewController(EmbedPreviewService embedPreviewService,
                              OnlyOfficeProperties properties,
                              OfficeDocumentFileService officeDocumentFileService) {
        this.embedPreviewService = embedPreviewService;
        this.properties = properties;
        this.officeDocumentFileService = officeDocumentFileService;
    }

    /**
     * 20260405-获取嵌入预览配置
     */
    @GetMapping("/config")
    @Operation(summary = "获取嵌入预览配置", description = "获取完整的嵌入预览配置，前端用于初始化编辑器")
    public R<EmbedPreviewConfigDTO> getEmbedConfig(
            @Parameter(description = "文件ID") @RequestParam Long fileId,
            @Parameter(description = "预览模式: view只读/edit编辑") @RequestParam(required = false, defaultValue = "view") String mode,
            @Parameter(description = "预览类型: iframe/popup/fullscreen") @RequestParam(required = false, defaultValue = "iframe") String previewType) {
        
        try {
            if (!properties.isEnabled()) {
                return R.fail("OnlyOffice未启用");
            }

            EmbedPreviewRequestDTO request = EmbedPreviewRequestDTO.builder()
                    .fileId(fileId)
                    .mode(mode)
                    .previewType(previewType)
                    .userId(LoginHelper.getUserId())
                    .userName(LoginHelper.getUsername())
                    .build();

            EmbedPreviewConfigDTO config = embedPreviewService.buildPreviewConfig(request);
            return R.ok(config);

        } catch (Exception e) {
            log.error("获取嵌入预览配置异常: fileId={}", fileId, e);
            return R.fail("获取预览配置失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-获取嵌入预览URL
     */
    @GetMapping("/url")
    @Operation(summary = "获取嵌入预览URL", description = "获取可用于iframe嵌入的预览URL")
    public R<String> getEmbedUrl(
            @Parameter(description = "文件ID") @RequestParam Long fileId,
            @Parameter(description = "文件URL") @RequestParam String fileUrl,
            @Parameter(description = "文件名") @RequestParam String fileName,
            @Parameter(description = "文件扩展名") @RequestParam String fileExtension,
            @Parameter(description = "预览类型: iframe/popup/fullscreen") @RequestParam(required = false, defaultValue = "iframe") String previewType) {
        
        try {
            if (!properties.isEnabled()) {
                return R.fail("OnlyOffice未启用");
            }

            EmbedPreviewRequestDTO request = EmbedPreviewRequestDTO.builder()
                    .fileId(fileId)
                    .fileUrl(fileUrl)
                    .fileName(fileName)
                    .fileExtension(fileExtension)
                    .mode("view")
                    .previewType(previewType)
                    .userId(LoginHelper.getUserId())
                    .userName(LoginHelper.getUsername())
                    .build();

            String url = switch (previewType) {
                case "popup" -> embedPreviewService.getPopupUrl(request);
                case "fullscreen" -> embedPreviewService.getFullscreenUrl(request);
                default -> embedPreviewService.getEmbedUrl(request);
            };

            return R.ok(url);

        } catch (Exception e) {
            log.error("获取嵌入预览URL异常: fileId={}", fileId, e);
            return R.fail("获取预览URL失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-获取下载URL
     */
    @GetMapping("/download")
    @Operation(summary = "获取下载URL", description = "获取嵌入预览模式的下载链接")
    public R<String> getDownloadUrl(
            @Parameter(description = "文件ID") @RequestParam Long fileId,
            @Parameter(description = "文件URL") @RequestParam String fileUrl) {
        
        try {
            // 20261114-chenweihua：这里必须返回带签名的回源地址。
            // 旧实现只拼 authType/userId，但 /fe/file/office-download/document 要求
            // fileId + sign + expires，调用方一访问就抛 MissingServletRequestParameterException
            // （Required request parameter 'fileId' ... is not present），即 14:09 那条后台报错。
            // 签名地址由 OfficeDocumentFileService 统一生成；基础地址未配置时退回调用方传入的 fileUrl。
            String downloadUrl = officeDocumentFileService.buildDocumentUrl(fileId);
            if (StrUtil.isBlank(downloadUrl)) {
                downloadUrl = fileUrl;
            }

            return R.ok(downloadUrl);

        } catch (Exception e) {
            log.error("获取下载URL异常: fileId={}", fileId, e);
            return R.fail("获取下载URL失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-批量获取嵌入预览配置
     */
    @PostMapping("/config/batch")
    @Operation(summary = "批量获取嵌入预览配置", description = "批量获取多个文件的嵌入预览配置")
    public R<BatchEmbedPreviewResponseDTO> getBatchEmbedConfig(
            @RequestBody BatchEmbedPreviewRequestDTO request) {
        
        try {
            if (!properties.isEnabled()) {
                return R.fail("OnlyOffice未启用");
            }

            Long userId = LoginHelper.getUserId();
            String userName = LoginHelper.getUsername();

            BatchEmbedPreviewResponseDTO response = embedPreviewService.buildBatchPreviewConfig(request, userId, userName);
            return R.ok(response);

        } catch (Exception e) {
            log.error("批量获取嵌入预览配置异常", e);
            return R.fail("批量获取预览配置失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-获取只读预览配置（快速预览）
     */
    @GetMapping("/quick-preview")
    @Operation(summary = "快速只读预览", description = "快速获取只读预览配置，适合文件列表中的快速预览")
    public R<EmbedPreviewConfigDTO> quickPreview(
            @Parameter(description = "文件ID") @RequestParam Long fileId) {
        
        try {
            if (!properties.isEnabled()) {
                return R.fail("OnlyOffice未启用");
            }

            EmbedPreviewConfigDTO config = embedPreviewService.buildViewOnlyConfig(
                    fileId, 
                    LoginHelper.getUserId(), 
                    LoginHelper.getUsername()
            );

            return R.ok(config);

        } catch (Exception e) {
            log.error("快速预览异常: fileId={}", fileId, e);
            return R.fail("快速预览失败: " + e.getMessage());
        }
    }
}