package org.flowengine.filemanager.web.office;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.filemanager.application.filemanager.dto.office.PdfConversionRequestDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.PdfConversionResultDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.PdfPageDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.PdfPreviewDTO;
import org.flowengine.filemanager.application.filemanager.service.office.PdfConversionService;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260405-PDF预览控制器
 * 提供PDF转换、预览、页面图片等接口
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/office/pdf")
@Tag(name = "PDF预览", description = "PDF转换预览相关接口")
public class PdfPreviewController {

    private final PdfConversionService pdfConversionService;

    public PdfPreviewController(PdfConversionService pdfConversionService) {
        this.pdfConversionService = pdfConversionService;
    }

    /**
     * 20260405-提交PDF转换任务
     */
    @PostMapping("/convert")
    @Operation(summary = "转换文档为PDF", description = "将Office文档转换为PDF格式进行预览")
    public R<PdfConversionResultDTO> convertToPdf(
            @Validated @RequestBody PdfConversionRequestDTO request,
            @Parameter(description = "用户ID") @RequestParam(required = false) Long userId) {

        try {
            if (userId != null) {
                request.setUserId(userId);
            }
            PdfConversionResultDTO result = pdfConversionService.submitConversionTask(request);
            return R.ok(result);
        } catch (Exception e) {
            log.error("PDF转换失败", e);
            return R.fail("PDF转换失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-获取转换状态
     */
    @GetMapping("/status/{taskId}")
    @Operation(summary = "获取转换状态", description = "查询PDF转换任务的状态和进度")
    public R<PdfConversionResultDTO> getConversionStatus(
            @Parameter(description = "任务ID") @PathVariable String taskId) {

        try {
            PdfPreviewDTO preview = pdfConversionService.getPdfPreviewInfo(taskId);
            if (preview == null) {
                return R.fail("任务不存在");
            }
            return R.ok(PdfConversionResultDTO.builder()
                    .taskId(taskId)
                    .status(preview.getStatus())
                    .pageCount(preview.getPageCount())
                    .progress(100)
                    .build());
        } catch (Exception e) {
            log.error("获取转换状态失败: taskId={}", taskId, e);
            return R.fail("获取转换状态失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-预览PDF
     */
    @GetMapping("/preview/{taskId}")
    @Operation(summary = "预览PDF", description = "返回PDF文件流进行预览")
    public ResponseEntity<Resource> previewPdf(
            @Parameter(description = "任务ID") @PathVariable String taskId) {

        try {
            Resource resource = pdfConversionService.getPdfResource(taskId);
            if (resource == null) {
                return ResponseEntity.notFound().build();
            }
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("inline", taskId + ".pdf");
            return ResponseEntity.ok().headers(headers).body(resource);
        } catch (Exception e) {
            log.error("预览PDF失败: taskId={}", taskId, e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * 20260405-获取PDF页数
     */
    @GetMapping("/pages/{taskId}")
    @Operation(summary = "获取PDF页数", description = "获取PDF文档的总页数")
    public R<Map<String, Object>> getPageCount(
            @Parameter(description = "任务ID") @PathVariable String taskId) {

        try {
            Integer pageCount = pdfConversionService.getPdfPageCount(taskId);
            if (pageCount == null || pageCount == 0) {
                return R.fail("PDF文件不存在或未转换完成");
            }
            return R.ok(Map.of("taskId", taskId, "pageCount", pageCount));
        } catch (Exception e) {
            log.error("获取PDF页数失败: taskId={}", taskId, e);
            return R.fail("获取页数失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-获取指定页图片
     */
    @GetMapping("/page/{taskId}/{pageNum}")
    @Operation(summary = "获取指定页图片", description = "获取PDF指定页面的图片用于分页预览")
    public ResponseEntity<Resource> getPageImage(
            @Parameter(description = "任务ID") @PathVariable String taskId,
            @Parameter(description = "页码") @PathVariable int pageNum) {

        try {
            Resource resource = pdfConversionService.getPageImage(taskId, pageNum);
            if (resource == null) {
                return ResponseEntity.notFound().build();
            }
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.IMAGE_PNG);
            return ResponseEntity.ok().headers(headers).body(resource);
        } catch (Exception e) {
            log.error("获取页面图片失败: taskId={}, page={}", taskId, pageNum, e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * 20260405-获取PDF缩略图
     */
    @GetMapping("/thumbnail/{taskId}")
    @Operation(summary = "获取PDF缩略图", description = "获取PDF文档的缩略图用于列表展示")
    public ResponseEntity<Resource> getThumbnail(
            @Parameter(description = "任务ID") @PathVariable String taskId) {

        try {
            Resource resource = pdfConversionService.getThumbnail(taskId);
            if (resource == null) {
                return ResponseEntity.notFound().build();
            }
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.IMAGE_PNG);
            return ResponseEntity.ok().headers(headers).body(resource);
        } catch (Exception e) {
            log.error("获取缩略图失败: taskId={}", taskId, e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * 20260405-获取预览信息
     */
    @GetMapping("/info/{taskId}")
    @Operation(summary = "获取预览信息", description = "获取PDF文档的预览信息，包括页数、文件大小等")
    public R<PdfPreviewDTO> getPreviewInfo(
            @Parameter(description = "任务ID") @PathVariable String taskId) {

        try {
            PdfPreviewDTO preview = pdfConversionService.getPdfPreviewInfo(taskId);
            if (preview == null) {
                return R.fail("PDF不存在或已过期");
            }
            return R.ok(preview);
        } catch (Exception e) {
            log.error("获取预览信息失败: taskId={}", taskId, e);
            return R.fail("获取预览信息失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-转换为图片列表
     */
    @PostMapping("/toImages")
    @Operation(summary = "转换为图片列表", description = "将PDF文档的每一页转换为图片列表")
    public R<List<PdfPageDTO>> convertToImages(
            @Parameter(description = "文件URL") @RequestParam String fileUrl,
            @Parameter(description = "用户ID") @RequestParam(required = false) Long userId) {

        try {
            List<PdfPageDTO> pages = pdfConversionService.convertToImages(fileUrl);
            return R.ok(pages);
        } catch (Exception e) {
            log.error("PDF转图片失败", e);
            return R.fail("转换失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-获取预览URL
     */
    @GetMapping("/url/{taskId}")
    @Operation(summary = "获取预览URL", description = "获取PDF文档的预览URL")
    public R<Map<String, String>> getPreviewUrl(
            @Parameter(description = "任务ID") @PathVariable String taskId) {

        try {
            String previewUrl = pdfConversionService.getPdfPreviewUrl(taskId);
            if (previewUrl == null) {
                return R.fail("PDF不存在或未转换完成");
            }
            return R.ok(Map.of("previewUrl", previewUrl));
        } catch (Exception e) {
            log.error("获取预览URL失败: taskId={}", taskId, e);
            return R.fail("获取预览URL失败: " + e.getMessage());
        }
    }
}
