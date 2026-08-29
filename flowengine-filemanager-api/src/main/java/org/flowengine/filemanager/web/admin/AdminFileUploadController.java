package org.flowengine.filemanager.web.admin;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.security.FileSecurityValidator;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileOperationService;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerPO;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * 20260407-文件上传兼容Controller
 * 兼容j前端API路径：/admin/file_upload/*
 */
@Slf4j
@RestController
@RequestMapping("/admin/file_upload")
public class AdminFileUploadController {

    /**
     * 文件管理器模块标识（对应存储路径: uploads/filemanager/yyyy-MM/）
     */
    private static final String MODULE_NAME = FileStorageUtils.MODULE_FILEMANAGER;

    private final FeFileOperationService operationService;
    private final FeFileManagerMapper fileManagerMapper;

    public AdminFileUploadController(FeFileOperationService operationService,
                                     FeFileManagerMapper fileManagerMapper) {
        this.operationService = operationService;
        this.fileManagerMapper = fileManagerMapper;
    }

    /**
     * 文件上传（直接上传）
     * POST /admin/file_upload/direct
     */
    @PostMapping("/direct")
    public R<List<Map<String, Object>>> uploadDirect(
            @RequestParam(value = "upfile", required = false) MultipartFile upfile,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "path", required = false) String path,
            @RequestParam(value = "parentId", required = false) String parentId,
            @RequestParam(value = "type", required = false, defaultValue = "normal") String type) {
        try {
            // 兼容不同前端版本：有的字段名叫 upfile，有的叫 file。
            // 这里统一兜底，避免前端升级或组件切换时因为字段名不一致而直接拒绝上传。
            MultipartFile uploadFile = resolveUploadFile(upfile, file);
            if (uploadFile == null || uploadFile.isEmpty()) {
                return R.fail("请选择要上传的文件");
            }

            // 安全验证：限制可上传内容，避免仅靠后缀名判断。
            FileSecurityValidator.ValidationResult validation = FileSecurityValidator.validate(uploadFile);
            if (!validation.isValid()) {
                log.warn("[Admin文件上传] 安全验证失败: {}, filename={}",
                    validation.getMessage(), validation.getOriginalName());
                return R.fail(validation.getMessage());
            }

            String userId = String.valueOf(LoginHelper.getUserId());
            String userName = LoginHelper.getUsername();

            // 按模块自动生成目录，保存路径与前端返回的 fileHref 保持一致。
            String saveDir = FileStorageUtils.ensureDirectory(MODULE_NAME);
            String originalFilename = uploadFile.getOriginalFilename();
            String savedName = originalFilename;
            String savePath = Paths.get(saveDir, savedName).toString();
            uploadFile.transferTo(Paths.get(savePath));

            String fileHref = "/" + FileStorageUtils.buildRelativePath(MODULE_NAME, savedName).replace(" ", "%20");
            String suffix = extractSuffix(originalFilename);
            String fileType = guessFileType(suffix);

            // 持久化文件记录，后续页面回显、下载、权限控制都依赖这里。
            Long parentIdLong = parentId != null && !parentId.isEmpty() ? Long.parseLong(parentId) : null;
            Long fileId = operationService.saveUploadedFile(
                originalFilename, uploadFile.getSize(), fileType, suffix,
                fileHref, savePath, parentIdLong, userId, userName
            );

            // 保持返回结构稳定，便于前端用最小改动对接。
            List<Map<String, Object>> result = new ArrayList<>();
            Map<String, Object> fileInfo = new HashMap<>();
            fileInfo.put("id", fileId);
            fileInfo.put("fileName", originalFilename);
            fileInfo.put("fileSize", uploadFile.getSize());
            fileInfo.put("fileType", fileType);
            fileInfo.put("fileHref", fileHref);
            result.add(fileInfo);

            log.info("[Admin文件上传] 成功: filename={}, size={}, type={}, userId={}, savePath={}",
                originalFilename, uploadFile.getSize(), suffix, userId, savePath);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[Admin文件上传] 失败: {}", e.getMessage(), e);
            return R.fail("文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 兼容前端不同字段名的上传文件参数。
     * <p>优先使用 upfile，后兼容 file，避免老页面、新页面同时存在时互相影响。</p>
     */
    private MultipartFile resolveUploadFile(MultipartFile upfile, MultipartFile file) {
        if (upfile != null && !upfile.isEmpty()) {
            return upfile;
        }
        return file;
    }

    /**
     * 文件在线预览。
     *
     * <p>与下载接口分离，避免图片使用 application/octet-stream + attachment 响应后
     * 被浏览器当作附件下载而不能在 img 标签中显示。</p>
     */
    @GetMapping("/preview")
    public void preview(@RequestParam String path, jakarta.servlet.http.HttpServletResponse response) {
        try {
            String decodedPath = java.net.URLDecoder.decode(path, java.nio.charset.StandardCharsets.UTF_8);
            FeFileManagerPO fileRecord = fileManagerMapper.selectLatestByFileHref(decodedPath);
            if (fileRecord == null || fileRecord.getFilePath() == null) {
                response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_NOT_FOUND);
                return;
            }

            // 统一文件管理会记录上传时的真实物理路径。运行目录可能随 IDE/部署方式变化，
            // 因此预览必须以数据库 file_path 为准，不能用当前 user.dir 重新拼接。
            Path filePath = Paths.get(fileRecord.getFilePath()).toAbsolutePath().normalize();
            if (!Files.isRegularFile(filePath)) {
                response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_NOT_FOUND);
                return;
            }

            String contentType = Files.probeContentType(filePath);
            response.setContentType(contentType != null ? contentType : "application/octet-stream");
            response.setHeader("Content-Disposition", "inline; filename*=UTF-8''" +
                java.net.URLEncoder.encode(filePath.getFileName().toString(), java.nio.charset.StandardCharsets.UTF_8));
            response.setContentLengthLong(Files.size(filePath));
            Files.copy(filePath, response.getOutputStream());
            response.getOutputStream().flush();
        } catch (Exception e) {
            log.error("文件预览失败: path={}", path, e);
            response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * 文件下载
     * GET /admin/file_upload/download
     */
    @GetMapping("/download")
    public void download(@RequestParam String path, jakarta.servlet.http.HttpServletResponse response) {
        try {
            // 拼接完整文件路径
            String fullPath = FileStorageUtils.getBasePath() + path;
            File file = new File(fullPath);
            if (!file.exists()) {
                response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            
            String fileName = file.getName();
            response.setContentType("application/octet-stream");
            response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + java.net.URLEncoder.encode(fileName, "UTF-8"));
            response.setHeader("Content-Length", String.valueOf(file.length()));
            
            try (InputStream is = new FileInputStream(file);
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

    private String extractSuffix(String filename) {
        if (filename != null && filename.contains(".")) {
            return filename.substring(filename.lastIndexOf(".") + 1).toLowerCase();
        }
        return "";
    }

    private String guessFileType(String suffix) {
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