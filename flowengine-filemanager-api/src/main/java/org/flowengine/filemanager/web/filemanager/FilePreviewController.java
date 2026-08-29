package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFilePreviewService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletResponse;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;

/**
 * 20260401-文件预览 Controller
 * 实现：图片预览、PDF预览、缩略图生成
 * 对应oa-jees…系统：FilePreviewController
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/preview")
public class FilePreviewController {

    private final FeFilePreviewService previewService;

    public FilePreviewController(FeFilePreviewService previewService) {
        this.previewService = previewService;
    }

    private static final String UPLOAD_DIR = "/tmp/flowengine/file/";

    /**
     * 20260401-生成预览
     */
    @GetMapping("/generate")
    public R<?> generatePreview(@RequestParam String filePath,
                                 @RequestParam String fileType,
                                 @RequestParam String fileSuffix) {
        try {
            FeFilePreviewService.PreviewResult result = previewService.generatePreview(filePath, fileType, fileSuffix);
            if (result.isSuccess()) {
                return R.ok(result);
            } else {
                return R.fail(result.getMessage());
            }
        } catch (Exception e) {
            log.error("生成预览失败", e);
            return R.fail("生成预览失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-预览图片
     */
    @GetMapping("/image/{dateDir}/{fileName}")
    public void previewImage(@PathVariable String dateDir,
                              @PathVariable String fileName,
                              HttpServletResponse response) {
        try {
            String filePath = UPLOAD_DIR + dateDir + "/" + fileName;
            File file = new File(filePath);
            if (!file.exists()) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            String mimeType = previewService.getMimeType(fileName);
            response.setContentType(mimeType);
            response.setHeader("Cache-Control", "max-age=86400");
            Files.copy(file.toPath(), response.getOutputStream());
        } catch (Exception e) {
            log.error("预览图片失败", e);
        }
    }

    /**
     * 20260401-预览PDF
     */
    @GetMapping("/pdf/{dateDir}/{fileName}")
    public void previewPdf(@PathVariable String dateDir,
                           @PathVariable String fileName,
                           HttpServletResponse response) {
        try {
            String filePath = UPLOAD_DIR + dateDir + "/" + fileName;
            File file = new File(filePath);
            if (!file.exists()) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            response.setContentType("application/pdf");
            response.setHeader("Content-Disposition", "inline; filename*=utf-8''" + fileName);
            Files.copy(file.toPath(), response.getOutputStream());
        } catch (Exception e) {
            log.error("预览PDF失败", e);
        }
    }

    /**
     * 20260401-获取缩略图
     */
    @GetMapping("/thumbnail/{dateDir}/{fileName}")
    public void getThumbnail(@PathVariable String dateDir,
                              @PathVariable String fileName,
                              HttpServletResponse response) {
        try {
            String filePath = UPLOAD_DIR + dateDir + "/" + fileName;
            String thumbnailPath = previewService.generateThumbnail(filePath, getSuffix(fileName));
            if (thumbnailPath != null) {
                File thumbnail = new File(thumbnailPath);
                if (thumbnail.exists()) {
                    response.setContentType("image/jpeg");
                    response.setHeader("Cache-Control", "max-age=86400");
                    Files.copy(thumbnail.toPath(), response.getOutputStream());
                    return;
                }
            }
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        } catch (Exception e) {
            log.error("获取缩略图失败", e);
        }
    }

    /**
     * 20260401-获取文件MIME类型
     */
    @GetMapping("/mime-type")
    public R<?>  getMimeType(@RequestParam String fileSuffix) {
        try {
            String mimeType = previewService.getMimeType(fileSuffix);
            return R.ok(mimeType);
        } catch (Exception e) {
            log.error("获取MIME类型失败", e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-生成文件图标缩略图
     */
    @GetMapping("/icon/{fileSuffix}")
    public void getIconThumbnail(@PathVariable String fileSuffix,
                                   HttpServletResponse response) {
        try {
            String iconPath = previewService.generateThumbnail(null, fileSuffix);
            if (iconPath != null) {
                File icon = new File(iconPath);
                if (icon.exists()) {
                    response.setContentType("image/png");
                    response.setHeader("Cache-Control", "max-age=86400");
                    Files.copy(icon.toPath(), response.getOutputStream());
                    return;
                }
            }
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        } catch (Exception e) {
            log.error("获取图标缩略图失败", e);
        }
    }

    private String getSuffix(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        return dotIndex > 0 ? fileName.substring(dotIndex + 1) : "";
    }
}
