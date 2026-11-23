package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.common.core.utils.SecurityPathUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.admin.application.business.service.SysIconService;
import org.flowengine.admin.domain.model.business.entity.SysIcon;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

@Slf4j
@Validated
@RestController("feSysIconController")
@RequestMapping("/fe/business/icon")
@RequiredArgsConstructor
public class SysIconController {

    private final SysIconService iconService;

    /**
     * 20261123-chenweihua：文件"业务确认"标记端口（可选注入，缺失时跳过确认不影响主流程）。
     */
    private final org.springframework.beans.factory.ObjectProvider<
            org.flowengine.common.core.file.FileReferenceMarker> fileReferenceMarker;

    @SaCheckPermission("system:icon:list")
    @GetMapping("/list")
    public R<List<SysIcon>> list() {
        return R.ok(iconService.listAll());
    }

    @SaCheckPermission("system:icon:list")
    @GetMapping("/system")
    public R<List<SysIcon>> listSystem() {
        return R.ok(iconService.listSystemIcons());
    }

    @SaCheckPermission("system:icon:list")
    @GetMapping("/collection")
    public R<List<SysIcon>> listMyCollection() {
        return R.ok(iconService.listMyCollection(LoginHelper.getUserId()));
    }

    @SaCheckPermission("system:icon:query")
    @GetMapping("/{id}")
    public R<SysIcon> getById(@PathVariable Long id) {
        return R.ok(iconService.getById(id));
    }

    @SaCheckPermission("system:icon:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody SysIcon icon) {
        iconService.save(icon);
        return R.ok();
    }

    @SaCheckPermission("system:icon:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody SysIcon icon) {
        iconService.save(icon);
        return R.ok();
    }

    @SaCheckPermission("system:icon:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        iconService.deleteById(id);
        return R.ok();
    }

    @SaCheckPermission("system:icon:edit")
    @PostMapping("/collection/add")
    public R<Void> addCollection(@RequestParam Long iconId) {
        iconService.addCollection(LoginHelper.getUserId(), LoginHelper.getUsername(), iconId);
        return R.ok();
    }

    @SaCheckPermission("system:icon:edit")
    @PostMapping("/collection/remove")
    public R<Void> removeCollection(@RequestParam Long iconId) {
        iconService.removeCollection(LoginHelper.getUserId(), iconId);
        return R.ok();
    }

    @SaCheckPermission("system:icon:list")
    @GetMapping("/categories")
    public R<List<String>> listCategories() {
        return R.ok(iconService.listCategories());
    }

    @SaCheckPermission("system:icon:add")
    @PostMapping("/upload")
    public R<Long> uploadIcon(@RequestParam String fileName,
                             @RequestParam String fileHref,
                             @RequestParam(required = false) String category) {
        try {
            SysIcon icon = iconService.registerIcon(fileName, fileHref, LoginHelper.getUserId(),
                LoginHelper.getUsername(), category);
            // 业务登记成功 → 该文件退出临时态，避免被 72h 回收任务清理
            fileReferenceMarker.ifAvailable(marker -> marker.markReferenced(fileHref));
            return R.ok(icon.getId());
        } catch (Exception e) {
            log.error("登记图标失败", e);
            return R.fail("登记失败: " + e.getMessage());
        }
    }

    @GetMapping("/image/{fileName}")
    public void getIconImage(@PathVariable String fileName, HttpServletResponse response) {
        try {
            // 安全加固（Semgrep CUSTOM_INJECTION-2）：文件名白名单校验 + 归一化根内校验，
            // 阻断 ../ 越权读取图标与头像文件（支持 avatar/2026-06/xxx.png 格式）。
            SecurityPathUtils.validateSegment(fileName, "fileName");
            String relativePath = FileStorageUtils.MODULE_AVATAR + "/" + fileName;
            java.io.File file = new java.io.File(SecurityPathUtils.resolveWithinRoot(FileStorageUtils.getBasePath(), relativePath));
            if (!file.exists()) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            String contentType = Files.probeContentType(file.toPath());
            if (contentType == null) contentType = "application/octet-stream";
            response.setContentType(contentType);
            try (var is = new java.io.FileInputStream(file);
                 var os = response.getOutputStream()) {
                is.transferTo(os);
            }
        } catch (IOException e) {
            log.error("读取图标文件失败", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }
}
