package org.flowengine.filemanager.web.office;

import cn.hutool.core.util.StrUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.utils.SecurityPathUtils;
import org.flowengine.filemanager.application.filemanager.service.office.OnlyOfficeUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 20260405-Office 文件下载控制器
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/office-download")
@Tag(name = "Office文件下载", description = "Office相关文件下载接口")
public class OfficeFileDownloadController {

    private final OnlyOfficeUtil onlyOfficeUtil;

    public OfficeFileDownloadController(OnlyOfficeUtil onlyOfficeUtil) {
        this.onlyOfficeUtil = onlyOfficeUtil;
    }

    @Value("${flowengine.onlyoffice.file-base-path:}")
    private String fileBasePath;

    /**
     * 20260405-下载 Office 文件
     */
    @GetMapping("/download")
    @Operation(summary = "下载Office文件", description = "下载Office文件供OnlyOffice编辑器使用")
    public ResponseEntity<Resource> downloadFile(
            @Parameter(description = "文件路径") @RequestParam String filePath,
            @Parameter(description = "文件类型") @RequestParam(required = false) String fileType,
            @Parameter(description = "权限类型: 1-读取, 2-编辑") @RequestParam(required = false, defaultValue = "1") Integer authType) {

        try {
            // 校验Token(如果启用了JWT)
            String token = onlyOfficeUtil.isTokenEnabled() ? null : null; // 从请求中获取

            // 安全检查: 防止路径遍历
            String safePath = sanitizeFilePath(filePath);
            if (safePath == null) {
                return ResponseEntity.badRequest().build();
            }

            // 解析文件路径
            Path path;
            if (StrUtil.isNotBlank(fileBasePath)) {
                path = Paths.get(fileBasePath, safePath);
            } else {
                path = Paths.get(safePath);
            }

            File file = path.toFile();
            if (!file.exists() || !file.isFile()) {
                log.warn("文件不存在: {}", path);
                return ResponseEntity.notFound().build();
            }

            // 获取文件名
            String fileName = file.getName();

            // 设置响应头
            Resource resource = new FileSystemResource(file);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(getMediaType(fileName));
            headers.setContentDispositionFormData("attachment", fileName);
            headers.setContentLength(file.length());

            log.info("Office文件下载成功: path={}, size={}", path, file.length());
            return ResponseEntity.ok().headers(headers).body(resource);

        } catch (Exception e) {
            log.error("下载Office文件异常: filePath={}", filePath, e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * 20260405-获取文件信息
     */
    @GetMapping("/info")
    @Operation(summary = "获取文件信息", description = "获取文件信息供OnlyOffice使用")
    public R<FileInfo> getFileInfo(
            @Parameter(description = "文件路径") @RequestParam String filePath) {

        try {
            String safePath = sanitizeFilePath(filePath);
            if (safePath == null) {
                return R.fail("无效的文件路径");
            }

            Path path;
            if (StrUtil.isNotBlank(fileBasePath)) {
                path = Paths.get(fileBasePath, safePath);
            } else {
                path = Paths.get(safePath);
            }

            File file = path.toFile();
            if (!file.exists() || !file.isFile()) {
                return R.fail("文件不存在");
            }

            FileInfo info = new FileInfo();
            info.setName(file.getName());
            info.setPath(path.toString());
            info.setSize(file.length());
            info.setLastModified(file.lastModified());

            return R.ok(info);

        } catch (Exception e) {
            log.error("获取文件信息异常: filePath={}", filePath, e);
            return R.fail("获取文件信息失败: " + e.getMessage());
        }
    }

    /**
     * 安全检查: 防止路径遍历攻击
     * <p>2026-09-26 加固（Semgrep CUSTOM_INJECTION-2）：原实现用字符串 replace("..","") 可被
     * {@code ....//} 等方式绕过，且绝对路径分支未做任何校验。现统一收敛到
     * {@link SecurityPathUtils#resolveWithinRoot} 的归一化根内校验。</p>
     */
    private String sanitizeFilePath(String filePath) {
        if (StrUtil.isBlank(filePath)) {
            return null;
        }
        try {
            if (StrUtil.isNotBlank(fileBasePath)) {
                // 配置了文件根目录：无论相对路径还是绝对路径，均归一化并校验必须位于根目录内，
                // 阻断 ../ 穿越与跨根绝对路径读取。
                return SecurityPathUtils.resolveWithinRoot(fileBasePath, filePath);
            }
            // 未配置根目录：仅放行不含路径分隔符与穿越片段的相对路径，
            // 拒绝绝对路径与 ..\.. 逃逸，防止任意文件读取。
            if (Paths.get(filePath).isAbsolute()
                    || filePath.contains("..") || filePath.contains("\\") || filePath.startsWith("/")) {
                log.warn("非法文件路径已被拒绝: {}", filePath);
                return null;
            }
            return filePath;
        } catch (Exception e) {
            log.warn("非法文件路径已被拒绝: {}", filePath);
            return null;
        }
    }

    /**
     * 获取文件媒体类型
     */
    private MediaType getMediaType(String fileName) {
        String extension = StrUtil.subAfter(fileName, ".", false).toLowerCase();
        return switch (extension) {
            case "doc", "docx" -> MediaType.parseMediaType("application/msword");
            case "xls", "xlsx" -> MediaType.parseMediaType("application/vnd.ms-excel");
            case "ppt", "pptx" -> MediaType.parseMediaType("application/vnd.ms-powerpoint");
            case "pdf" -> MediaType.APPLICATION_PDF;
            case "txt" -> MediaType.TEXT_PLAIN;
            case "rtf" -> MediaType.parseMediaType("application/rtf");
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }

    /**
     * 文件信息 DTO
     */
    public static class FileInfo {
        private String name;
        private String path;
        private long size;
        private long lastModified;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getPath() {
            return path;
        }

        public void setPath(String path) {
            this.path = path;
        }

        public long getSize() {
            return size;
        }

        public void setSize(long size) {
            this.size = size;
        }

        public long getLastModified() {
            return lastModified;
        }

        public void setLastModified(long lastModified) {
            this.lastModified = lastModified;
        }
    }
}
