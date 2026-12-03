package org.flowengine.filemanager.web.filemanager;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileAuthShareService;
import org.flowengine.filemanager.application.filemanager.service.FeFileManagerEnhancedService;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileVersion;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileVersionRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.web.bind.annotation.*;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 01 文件历史版本 REST 端点。
 *
 * <p>版本服务（createVersion/getVersionList/restoreVersion）早已存在但<b>无任何 REST 暴露</b>，
 * 前端也没有版本入口，导致「在线编辑覆盖写不可回滚」。本控制器把既有能力接到生产：
 * 列表 / 回滚 / 下载，均带归属与权限校验（复用 canDownload/canEdit，与下载链路口径一致）。</p>
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/version")
@Tag(name = "文件历史版本", description = "版本列表/回滚/下载")
@SaCheckLogin
public class FileVersionController {

    private final FeFileManagerEnhancedService enhancedService;
    private final FileVersionRepository fileVersionRepository;
    private final FileManagerRepository fileManagerRepository;
    private final FeFileAuthShareService authShareService;
    private final FileStorage fileStorage;

    public FileVersionController(FeFileManagerEnhancedService enhancedService,
                                 FileVersionRepository fileVersionRepository,
                                 FileManagerRepository fileManagerRepository,
                                 FeFileAuthShareService authShareService,
                                 FileStorage fileStorage) {
        this.enhancedService = enhancedService;
        this.fileVersionRepository = fileVersionRepository;
        this.fileManagerRepository = fileManagerRepository;
        this.authShareService = authShareService;
        this.fileStorage = fileStorage;
    }

    @GetMapping("/list")
    @Operation(summary = "版本列表", description = "分页查询文件历史版本（含当前版本）")
    public R<Map<String, Object>> list(@RequestParam Long fileId,
                                       @RequestParam(defaultValue = "1") int pageNo,
                                       @RequestParam(defaultValue = "20") int pageSize) {
        String userId = LoginHelper.getUserIdStr();
        if (!authShareService.canDownload(fileId, userId)) {
            return R.fail("无权查看该文件版本");
        }
        // 分页带上限，禁止无 limit 全量（规范 §3.1）
        int safeSize = Math.min(Math.max(pageSize, 1), 100);
        return R.ok(enhancedService.getVersionList(fileId, Math.max(pageNo, 1), safeSize));
    }

    @PostMapping("/restore")
    @Operation(summary = "回滚到历史版本", description = "将文件内容恢复为指定历史版本")
    public R<Boolean> restore(@RequestParam Long versionId) {
        var versionOpt = fileVersionRepository.findById(versionId);
        if (versionOpt.isEmpty()) {
            return R.fail("版本不存在");
        }
        FileVersion version = versionOpt.get();
        Long fileId = version.getFileId();
        String userId = LoginHelper.getUserIdStr();
        // 回滚属写操作：须为所有者或持编辑授权（与 canEdit 口径一致）
        if (!authShareService.canEdit(fileId, userId, LoginHelper.isAdmin())) {
            return R.fail("无权回滚该文件");
        }
        boolean ok = enhancedService.restoreVersion(versionId);
        return ok ? R.ok(true) : R.fail("回滚失败");
    }

    @GetMapping("/download")
    @Operation(summary = "下载历史版本", description = "下载指定历史版本的文件内容")
    public void download(@RequestParam Long versionId, HttpServletResponse response) {
        try {
            var versionOpt = fileVersionRepository.findById(versionId);
            if (versionOpt.isEmpty()) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            FileVersion version = versionOpt.get();
            String userId = LoginHelper.getUserIdStr();
            if (!authShareService.canDownload(version.getFileId(), userId)) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            String physicalPath = fileStorage.resolvePhysicalPath(version.getFilePath(), version.getFileHref());
            if (physicalPath == null || !fileStorage.exists(physicalPath)) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            String fileName = version.getFileName() != null ? version.getFileName() : "version-" + version.getVersionNum();
            response.setContentType("application/octet-stream");
            response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''"
                    + URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20"));
            response.setContentLengthLong(fileStorage.size(physicalPath));
            try (InputStream in = fileStorage.open(physicalPath); OutputStream out = response.getOutputStream()) {
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    out.write(buffer, 0, n);
                }
                out.flush();
            }
        } catch (Exception e) {
            log.error("下载历史版本失败: versionId={}", versionId, e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }
}