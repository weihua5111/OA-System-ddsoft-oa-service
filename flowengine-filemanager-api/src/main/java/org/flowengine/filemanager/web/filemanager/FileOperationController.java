package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.security.FileSecurityValidator;
import org.flowengine.common.core.utils.SecurityPathUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.dto.CopyFileRequest;
import org.flowengine.filemanager.application.filemanager.dto.CopyFileResultDTO;
import org.flowengine.filemanager.application.filemanager.dto.CreateDocRequest;
import org.flowengine.filemanager.application.filemanager.dto.FeFileUploadDTO;
import org.flowengine.filemanager.application.filemanager.service.FeFileOperationService;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.*;

/**
 * 20260401-文件操作控制器
 * 高性能拆分：使用独立FeFileOperationService
 */
@Slf4j
@RestController
@Tag(name = "文件操作控制器", description = "文件操作相关接口")
@RequestMapping("/fe/file/operation")
public class FileOperationController {

    private final FeFileOperationService operationService;
    // 20261005-chenweihua：文件存储端口，上传落盘/下载读取统一走存储抽象
    private final FileStorage fileStorage;

    public FileOperationController(FeFileOperationService operationService, FileStorage fileStorage) {
        this.operationService = operationService;
        this.fileStorage = fileStorage;
    }

    /**
     * 文件安全验证（兼容旧接口）
     */
    private FileSecurityValidator.ValidationResult validateFile(MultipartFile file) {
        FileSecurityValidator.ValidationResult result = FileSecurityValidator.validate(file);
        if (!result.isValid()) {
            log.warn("[文件上传] 安全验证失败: {}, filename={}",
                result.getMessage(), result.getOriginalName());
            return result;
        }

        // 20261018-chenweihua-安全整改（H-8）：validate() 的黑名单只覆盖可执行/脚本类，
        // html/svg/xml 放行；本模块落盘目录静态映射 + security.excludes 的 /**/*.html
        // 会让上传的脚本文件匿名可访问，构成同源存储型 XSS。
        // 收敛在本方法内，返回类型不变，调用方无需改动。
        String originalName = file.getOriginalFilename();
        String suffix = originalName == null ? ""
            : originalName.substring(originalName.lastIndexOf(".") + 1).toLowerCase(java.util.Locale.ROOT);
        if (FileSecurityValidator.XSS_CAPABLE_EXTENSIONS.contains(suffix)) {
            log.warn("[Security] 文件上传命中可执行脚本后缀: filename={}, suffix={}", originalName, suffix);
            FileSecurityValidator.ValidationResult rejected = new FileSecurityValidator.ValidationResult();
            rejected.setValid(false);
            rejected.setMessage("不支持的文件类型: ." + suffix);
            return rejected;
        }
        return result;
    }

    @PostMapping("/folder/create")
    public R<Long> createFolder(@RequestParam String folderName,
                                 @RequestParam(required = false) Long parentId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            Long id = operationService.createFolder(folderName, parentId, userId, userName);
            return R.ok(id);
        } catch (Exception e) {
            log.error("创建文件夹失败", e);
            return R.fail("创建失败: " + e.getMessage());
        }
    }

    @PostMapping("/upload")
    public R<Long> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) Long parentId,
            @RequestParam(required = false) Long libraryId,
            @RequestParam(required = false, defaultValue = "0") String isPublic,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String tags) {
        try {
            // 安全验证
            FileSecurityValidator.ValidationResult validation = validateFile(file);
            if (!validation.isValid()) {
                return R.fail(validation.getMessage());
            }

            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            String originalFilename = file.getOriginalFilename();
            String suffix = originalFilename != null && originalFilename.contains(".")
                    ? originalFilename.substring(originalFilename.lastIndexOf(".") + 1).toLowerCase()
                    : "";
            String fileType = guessFileType(suffix);

            // 保存文件到上传目录（按模块+年月分类）
            String saveDir = fileStorage.ensureDirectory(FileStorage.MODULE_FILEMANAGER);
            String savedName = UUID.randomUUID() + "." + suffix;
            String savePath = saveDir + savedName;
            try (InputStream uploadIn = file.getInputStream()) {
                fileStorage.write(uploadIn, savePath);
            }

            // 生成访问URL（使用相对路径）
            String fileHref = fileStorage.buildRelativePath(FileStorage.MODULE_FILEMANAGER, savedName);
            String filePath = savePath;

            FeFileUploadDTO dto = new FeFileUploadDTO();
            dto.setFileName(originalFilename);
            dto.setFileSize(file.getSize());
            dto.setFileType(fileType);
            dto.setFileSuffix(suffix);
            dto.setFileParentId(parentId);
            dto.setLibraryId(libraryId);
            dto.setIsPublic(isPublic);
            dto.setDescription(description);
            dto.setTags(tags);

            Long id = operationService.saveFile(dto, fileHref, filePath, userId, userName);
            return R.ok(id);
        } catch (Exception e) {
            log.error("文件上传失败", e);
            return R.fail("上传失败: " + e.getMessage());
        }
    }

    @PostMapping("/recycle")
    public R<Boolean> moveToRecycle(@RequestBody List<Long> fileIds) {
        try {
            String userId = LoginHelper.getUserIdStr();
            operationService.moveToRecycle(fileIds, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("移动到回收站失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    @PostMapping("/restore")
    public R<Boolean> restoreFromRecycle(@RequestBody List<Long> fileIds) {
        try {
            String userId = LoginHelper.getUserIdStr();
            operationService.restoreFromRecycle(fileIds, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("还原文件失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    @PostMapping("/delete")
    public R<Boolean> permanentDelete(@RequestBody List<Long> fileIds) {
        try {
            String userId = LoginHelper.getUserIdStr();
            operationService.permanentDelete(fileIds, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("彻底删除失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    @PostMapping("/move")
    public R<Boolean> moveFile(@RequestParam Long fileId, @RequestParam(required = false) Long targetParentId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            operationService.moveFile(fileId, targetParentId, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("移动文件失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    @PostMapping("/update-sort-order")
    @Operation(summary = "更新文件排序", description = "更新文件的排序值")
    public R<Boolean> updateSortOrder(@RequestParam Long fileId, @RequestParam Integer sortOrder) {
        try {
            String userId = LoginHelper.getUserIdStr();
            operationService.updateSortOrder(fileId, sortOrder, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("更新排序失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    @PostMapping("/rename")
    @Operation(summary = "重命名文件", description = "重命名指定ID的文件")
    public R<Boolean> renameFile(@RequestParam Long fileId, @RequestParam String newName) {
        try {
            String userId = LoginHelper.getUserIdStr();
            operationService.renameFile(fileId, newName, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("重命名失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 20260428-创建Office文档
     * 支持 Word (.docx)、Excel (.xlsx)、PPT (.pptx)、TXT (.txt)
     */
    @PostMapping("/create-doc")
    @Operation(summary = "创建Office文档", description = "创建空白Word/Excel/PPT/TXT文档")
    public R<Long> createDocument(@Valid @RequestBody CreateDocRequest request) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            Long fileId = operationService.createOfficeDocument(request, userId, userName);
            return R.ok(fileId);
        } catch (IllegalArgumentException e) {
            log.warn("[CreateDoc] 参数验证失败: {}", e.getMessage());
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("创建文档失败", e);
            return R.fail("创建失败: " + e.getMessage());
        }
    }

    /**
     * 20260428-复制文件
     * 将指定文件复制到目标目录
     */
    @PostMapping("/copy")
    @Operation(summary = "复制文件", description = "将一个或多个文件复制到目标目录")
    public R<List<CopyFileResultDTO>> copyFiles(@Valid @RequestBody CopyFileRequest request) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            List<CopyFileResultDTO> results = operationService.copyFiles(request, userId, userName);
            return R.ok(results);
        } catch (IllegalArgumentException e) {
            log.warn("[CopyFile] 参数验证失败: {}", e.getMessage());
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("复制文件失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-文件下载
     */
    @GetMapping("/download/{yearMonth}/{fileName}")
    public void downloadFile(@PathVariable String yearMonth,
                             @PathVariable String fileName,
                             jakarta.servlet.http.HttpServletResponse response) {
        try {
            // 安全加固（Semgrep CUSTOM_INJECTION-2）：路径片段白名单校验 + 归一化根内校验，
            // 阻断 ../、绝对路径越权下载（支持 filemanager/2026-06/xxx.png 格式）。
            SecurityPathUtils.validateSegment(yearMonth, "yearMonth");
            SecurityPathUtils.validateSegment(fileName, "fileName");
            String relativePath = FileStorage.MODULE_FILEMANAGER + "/" + yearMonth + "/" + fileName;
            String filePath = SecurityPathUtils.resolveWithinRoot(fileStorage.basePath(), relativePath);
            if (!fileStorage.exists(filePath)) {
                response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            response.setContentType("application/octet-stream");
            response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + java.net.URLEncoder.encode(fileName, "UTF-8"));
            response.setHeader("Content-Length", String.valueOf(fileStorage.size(filePath)));
            try (InputStream is = fileStorage.open(filePath);
                 OutputStream os = response.getOutputStream()) {
                byte[] buffer = new byte[8192];
                int bytesRead;
                while ((bytesRead = is.read(buffer)) != -1) {
                    os.write(buffer, 0, bytesRead);
                }
                os.flush();
            }
        } catch (Exception e) {
            log.error("文件下载失败", e);
        }
    }

    private static String guessFileType(String suffix) {
        return switch (suffix.toLowerCase()) {
            case "folder" -> "folder";
            case "jpg", "jpeg", "png", "gif", "bmp", "webp", "svg" -> "image";
            case "mp4", "avi", "mov", "wmv", "flv", "mkv", "webm" -> "video";
            case "mp3", "wav", "flac", "aac", "ogg", "wma" -> "audio";
            case "pdf" -> "pdf";
            case "doc", "docx" -> "word";
            case "xls", "xlsx" -> "excel";
            case "ppt", "pptx" -> "ppt";
            case "txt", "md", "json", "xml", "yaml", "yml" -> "text";
            case "zip", "rar", "7z", "tar", "gz" -> "zip";
            default -> "other";
        };
    }
}
