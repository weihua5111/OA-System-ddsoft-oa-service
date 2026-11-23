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

    /**
     * 20261123-chenweihua：原 {@code POST /fe/file/operation/upload} 已删除。
     * 它和 {@code /fe/file-manager/upload} 是同一件事的两份实现（都写文件管理器目录，
     * 都返回文件记录 ID），而 oa-web / oa-electron / appfa 三个仓对它的调用次数为 0，
     * 属于历史遗留死代码。文件管理器上传统一走 {@code /fe/file-manager/upload}，
     * 其它业务上传统一走 {@code /admin/file_upload/direct}。
     */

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
