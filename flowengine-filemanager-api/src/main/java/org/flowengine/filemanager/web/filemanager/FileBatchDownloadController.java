package org.flowengine.filemanager.web.filemanager;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileAuthShareService;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.web.bind.annotation.*;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 04 批量 / 文件夹打包下载（企业网盘必备，原模块完全缺失）。
 *
 * <p>流式 ZipOutputStream 直写响应：逐文件读 8KB 缓冲写出，内存恒定，避免整包驻留导致 OOM。
 * 每个文件独立做 canDownload 鉴权（与单文件下载同口径），无权文件跳过。
 * 文件夹经递归 CTE 取整棵子树，保留目录层级打包。</p>
 *
 * <p>说明：当前为同步流式打包，适配中等规模批量；超大规模（万级文件）的异步任务+进度
 * 属后续增强（清单 P1-04 已注明），不影响本端点正确性。</p>
 */
@Slf4j
@RestController
@RequestMapping("/fe/file-manager/download")
@Tag(name = "文件打包下载", description = "批量/文件夹 zip 打包下载")
@SaCheckLogin
public class FileBatchDownloadController {

    private final FileManagerRepository fileManagerRepository;
    private final FeFileAuthShareService authShareService;
    private final FileStorage fileStorage;

    public FileBatchDownloadController(FileManagerRepository fileManagerRepository,
                                       FeFileAuthShareService authShareService,
                                       FileStorage fileStorage) {
        this.fileManagerRepository = fileManagerRepository;
        this.authShareService = authShareService;
        this.fileStorage = fileStorage;
    }

    @PostMapping("/batch")
    @Operation(summary = "批量打包下载", description = "按文件ID列表流式打包 zip")
    public void batch(@RequestBody List<Long> fileIds, HttpServletResponse response) {
        if (fileIds == null || fileIds.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        String userId = LoginHelper.getUserIdStr();
        List<Map<String, Object>> files = fileManagerRepository.selectPhysicalPathsByIds(fileIds);
        streamZip(files, userId, null, "batch-download.zip", response);
    }

    @GetMapping("/folder/{folderId}")
    @Operation(summary = "文件夹打包下载", description = "递归打包文件夹整棵子树，保留目录层级")
    public void folder(@PathVariable Long folderId, HttpServletResponse response) {
        String userId = LoginHelper.getUserIdStr();
        if (!authShareService.canDownload(folderId, userId)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        var folderOpt = fileManagerRepository.findById(folderId);
        if (folderOpt.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        List<Long> descendantIds = fileManagerRepository.selectDescendantIds(folderId);
        List<Map<String, Object>> files = fileManagerRepository.selectPhysicalPathsByIds(descendantIds);
        String zipName = folderOpt.get().getFileName() + ".zip";
        // 以文件夹自身路径为前缀基准，打包时剥离，保留相对层级
        String basePath = folderOpt.get().getFileParentPath();
        String folderName = folderOpt.get().getFileName();
        String prefix = (basePath == null || basePath.isEmpty() ? "" : basePath) + "/" + folderName;
        streamZip(files, userId, prefix, zipName, response);
    }

    /**
     * 流式打包。prefix 非空时按 file_parent_path 剥离前缀保留相对层级；为空时用文件名（重名加序号）。
     */
    private void streamZip(List<Map<String, Object>> files, String userId, String prefix,
                           String zipName, HttpServletResponse response) {
        response.setContentType("application/zip");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''"
                + URLEncoder.encode(zipName, StandardCharsets.UTF_8).replace("+", "%20"));
        Set<String> usedNames = new HashSet<>();
        int written = 0;
        try (OutputStream raw = response.getOutputStream(); ZipOutputStream zos = new ZipOutputStream(raw)) {
            for (Map<String, Object> f : files) {
                Long id = f.get("id") != null ? ((Number) f.get("id")).longValue() : null;
                String fileType = (String) f.get("fileType");
                if (id == null || "folder".equals(fileType) || "dir".equals(fileType)) {
                    continue;
                }
                if (!authShareService.canDownload(id, userId)) {
                    continue;
                }
                String physicalPath = fileStorage.resolvePhysicalPath((String) f.get("filePath"), (String) f.get("fileHref"));
                if (physicalPath == null || !fileStorage.exists(physicalPath)) {
                    continue;
                }
                String entryName = buildEntryName(f, prefix, usedNames);
                zos.putNextEntry(new ZipEntry(entryName));
                try (InputStream in = fileStorage.open(physicalPath)) {
                    byte[] buffer = new byte[8192];
                    int n;
                    while ((n = in.read(buffer)) != -1) {
                        zos.write(buffer, 0, n);
                    }
                }
                zos.closeEntry();
                written++;
            }
            zos.finish();
            log.info("[打包下载] 完成: zip={}, 文件数={}", zipName, written);
        } catch (Exception e) {
            log.error("[打包下载] 失败: zip={}", zipName, e);
        }
    }

    private String buildEntryName(Map<String, Object> f, String prefix, Set<String> usedNames) {
        String fileName = (String) f.get("fileName");
        if (fileName == null || fileName.isEmpty()) {
            fileName = "file-" + f.get("id");
        }
        String name;
        if (prefix != null) {
            // 文件夹打包：file_parent_path 形如 /a/b/folder，剥离 prefix 得相对目录
            String parentPath = (String) f.get("fileParentPath");
            String rel = "";
            if (parentPath != null && parentPath.startsWith(prefix)) {
                rel = parentPath.substring(prefix.length());
                if (rel.startsWith("/")) {
                    rel = rel.substring(1);
                }
            }
            name = rel.isEmpty() ? fileName : rel + "/" + fileName;
        } else {
            name = fileName;
        }
        // 重名消解：追加序号，避免 ZipEntry 重名覆盖
        String unique = name;
        int seq = 1;
        while (!usedNames.add(unique)) {
            int dot = name.lastIndexOf('.');
            unique = dot > 0 ? name.substring(0, dot) + " (" + seq + ")" + name.substring(dot) : name + " (" + seq + ")";
            seq++;
        }
        return unique;
    }
}