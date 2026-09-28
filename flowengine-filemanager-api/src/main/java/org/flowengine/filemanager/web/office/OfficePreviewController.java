package org.flowengine.filemanager.web.office;

import cn.hutool.core.util.StrUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.utils.SecurityPathUtils;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeConversionDTO.*;
import org.flowengine.filemanager.application.filemanager.service.office.OfficeConversionService;
import org.flowengine.filemanager.config.OnlyOfficeProperties;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 20260405-Office预览控制器
 * 方案一：转换API预览服务
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/office/preview")
@Tag(name = "Office预览服务", description = "Office文档预览相关接口")
public class OfficePreviewController {

    private final OfficeConversionService conversionService;
    private final OnlyOfficeProperties properties;

    public OfficePreviewController(OfficeConversionService conversionService,
                               OnlyOfficeProperties properties) {
        this.conversionService = conversionService;
        this.properties = properties;
    }

    /**
     * 20260405-转换文档为PDF（同步）
     */
    @PostMapping("/convert")
    @Operation(summary = "转换文档为PDF", description = "将Office文档同步转换为PDF格式")
    public R<ConversionResultDTO> convertToPdf(
            @RequestBody ConversionRequestDTO request) {

        try {
            // 设置默认输出格式
            String targetFormat = StrUtil.isNotBlank(request.getOutputFormat()) ? request.getOutputFormat() : "pdf";

            ConversionResultDTO result = conversionService.convert(request.getFileUrl(), targetFormat);

            if ("completed".equals(result.getStatus())) {
                return R.ok(result);
            } else {
                return R.fail("转换失败: " + result.getErrorMsg());
            }

        } catch (Exception e) {
            log.error("转换文档异常", e);
            return R.fail("转换异常: " + e.getMessage());
        }
    }

    /**
     * 20260405-异步转换文档
     */
    @PostMapping("/convert-async")
    @Operation(summary = "异步转换文档", description = "异步转换文档，返回任务ID用于查询进度")
    public R<String> convertAsync(
            @RequestBody ConversionRequestDTO request) {

        try {
            String targetFormat = StrUtil.isNotBlank(request.getOutputFormat()) ? request.getOutputFormat() : "pdf";

            String taskId = conversionService.convertAsync(request.getFileUrl(), targetFormat).toString();

            return R.ok(taskId);

        } catch (Exception e) {
            log.error("异步转换异常", e);
            return R.fail("异步转换启动失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-查询转换状态
     */
    @GetMapping("/status/{taskId}")
    @Operation(summary = "查询转换状态", description = "根据任务ID查询文档转换进度")
    public R<ConversionStatusDTO> getConversionStatus(
            @Parameter(description = "任务ID") @PathVariable String taskId) {
        
        try {
            ConversionStatusDTO status = conversionService.getStatus(taskId);
            return R.ok(status);
            
        } catch (Exception e) {
            log.error("查询转换状态异常: taskId={}", taskId, e);
            return R.fail("查询状态失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-获取转换结果
     */
    @GetMapping("/result/{taskId}")
    @Operation(summary = "获取转换结果", description = "获取转换完成后的文件信息")
    public R<ConversionResultDTO> getConversionResult(
            @Parameter(description = "任务ID") @PathVariable String taskId) {
        
        try {
            ConversionResultDTO result = conversionService.getResult(taskId);
            
            if (result != null) {
                return R.ok(result);
            } else {
                return R.fail("任务不存在或转换未完成");
            }
            
        } catch (Exception e) {
            log.error("获取转换结果异常: taskId={}", taskId, e);
            return R.fail("获取结果失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-下载转换后的文件
     */
    @GetMapping("/download/{fileName:.+}")
    @Operation(summary = "下载转换后的文件", description = "下载已转换的PDF/HTML文件")
    public ResponseEntity<Resource> downloadConvertedFile(
            @Parameter(description = "文件名") @PathVariable String fileName) {
        
        try {
            // 安全加固（Semgrep CUSTOM_INJECTION-2）：归一化并校验必须位于 PDF 缓存目录内，
            // 阻断 ../ 越权下载转换缓存文件。
            Path filePath = Paths.get(SecurityPathUtils.resolveWithinRoot(properties.getPdfCachePath(), fileName));
            File file = filePath.toFile();
            
            if (!file.exists() || !file.isFile()) {
                return ResponseEntity.notFound().build();
            }
            
            Resource resource = new FileSystemResource(file);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(getMediaType(fileName));
            headers.setContentDispositionFormData("attachment", fileName);
            headers.setContentLength(file.length());
            
            return ResponseEntity.ok().headers(headers).body(resource);
            
        } catch (Exception e) {
            log.error("下载转换文件异常: fileName={}", fileName, e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * 20260405-生成缩略图
     */
    @GetMapping("/thumbnail")
    @Operation(summary = "生成缩略图", description = "根据文件URL生成预览缩略图")
    public R<ThumbnailResultDTO> generateThumbnail(
            @Parameter(description = "文件URL") @RequestParam String fileUrl,
            @Parameter(description = "缩略图宽度") @RequestParam(required = false) Integer width,
            @Parameter(description = "缩略图高度") @RequestParam(required = false) Integer height,
            @Parameter(description = "文件ID") @RequestParam(required = false) Long fileId) {

        try {
            int w = width != null ? width : 200;
            int h = height != null ? height : 150;

            ThumbnailResultDTO result = conversionService.generateThumbnail(fileUrl, w, h);

            if (result != null) {
                return R.ok(result);
            } else {
                return R.fail("生成缩略图失败");
            }

        } catch (Exception e) {
            log.error("生成缩略图异常: fileUrl={}", fileUrl, e);
            return R.fail("生成缩略图失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-获取支持的转换格式
     */
    @GetMapping("/supported-formats")
    @Operation(summary = "获取支持的转换格式", description = "获取文档转换服务支持的输入输出格式")
    public R<SupportedFormatsDTO> getSupportedFormats() {
        try {
            SupportedFormatsDTO formats = conversionService.getSupportedFormats();
            return R.ok(formats);
        } catch (Exception e) {
            log.error("获取支持的格式异常", e);
            return R.fail("获取格式失败: " + e.getMessage());
        }
    }

    /**
     * 获取文件媒体类型
     */
    private MediaType getMediaType(String fileName) {
        String extension = StrUtil.subAfter(fileName, ".", false).toLowerCase();
        return switch (extension) {
            case "pdf" -> MediaType.APPLICATION_PDF;
            case "html", "htm" -> MediaType.TEXT_HTML;
            case "png" -> MediaType.IMAGE_PNG;
            case "jpg", "jpeg" -> MediaType.IMAGE_JPEG;
            case "gif" -> MediaType.IMAGE_GIF;
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }
}