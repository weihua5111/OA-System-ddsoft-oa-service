package org.flowengine.filemanager.web.filemanager;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FileAdminService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 12 管理控制台 + P2-10 异常告警端点（仅管理员）。
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/admin")
@Tag(name = "文件管理控制台", description = "存储总览/容量排行/异常告警")
@SaCheckLogin
public class FileAdminController {

    private final FileAdminService adminService;

    public FileAdminController(FileAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/overview")
    @Operation(summary = "存储总览", description = "文件数/总大小/文件夹数/用户数 + 容量排行")
    public R<Map<String, Object>> overview() {
        if (!LoginHelper.isAdmin()) {
            return R.fail("仅管理员可访问");
        }
        return R.ok(adminService.overview());
    }

    @GetMapping("/capacity")
    @Operation(summary = "容量排行", description = "按用户已用容量排行（前 N）")
    public R<List<Map<String, Object>>> capacity(@RequestParam(defaultValue = "20") int limit) {
        if (!LoginHelper.isAdmin()) {
            return R.fail("仅管理员可访问");
        }
        return R.ok(adminService.capacityTop(limit));
    }

    @GetMapping("/alerts")
    @Operation(summary = "异常行为告警", description = "近 1 小时批量删除/下载超阈值的用户")
    public R<List<Map<String, Object>>> alerts() {
        if (!LoginHelper.isAdmin()) {
            return R.fail("仅管理员可访问");
        }
        return R.ok(adminService.anomalyAlerts());
    }
}