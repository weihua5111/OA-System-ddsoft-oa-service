package org.flowengine.filemanager.web.admin;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileIntegrityService;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 兼容j前端API路径：/admin/file_integrity/*
 */
@Slf4j
@RestController
@RequestMapping("/admin/file_integrity")
@SaCheckLogin
public class AdminFileIntegrityController {

    private final FeFileIntegrityService integrityService;

    public AdminFileIntegrityController(FeFileIntegrityService integrityService) {
        this.integrityService = integrityService;
    }

    /**
     * R2-C 审计 C-14：文件完整性检查/修复属运维管理操作，仅超管/租户管理员可触发。
     * 模块内无已注册的 file:integrity:* 权限点，沿用本模块 scanPhysicalFiles 的
     * LoginHelper 管理员判定口径，避免新增未注册权限点导致全员 403。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    /**
     * 检查文件完整性
     * POST /admin/file_integrity/check
     */
    @PostMapping("/check")
    public R<?> checkIntegrity(@RequestBody Map<String, Object> params) {
        if (!isAdminOperator()) {
            return R.fail("无权限执行文件完整性检查（仅管理员可用）");
        }
        try {
            String userId = org.flowengine.common.satoken.utils.LoginHelper.getUserIdStr();
            String parentPath = params.containsKey("parentPath") ? (String) params.get("parentPath") : null;
            Map<String, Object> result = integrityService.checkFileIntegrityFull(parentPath, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("检查文件完整性失败", e);
            return R.fail("检查文件完整性失败: " + e.getMessage());
        }
    }

    /**
     * 批量删除缺失文件记录
     * POST /admin/file_integrity/batchDelete
     */
    @PostMapping("/batchDelete")
    public R<?> batchDeleteMissing(@RequestBody Map<String, Object> params) {
        if (!isAdminOperator()) {
            return R.fail("无权限执行批量删除（仅管理员可用）");
        }
        try {
            String userId = org.flowengine.common.satoken.utils.LoginHelper.getUserIdStr();
            @SuppressWarnings("unchecked")
            List<Number> fileIdsRaw = (List<Number>) params.get("fileIds");
            List<Long> fileIds = fileIdsRaw.stream().map(Number::longValue).toList();
            Map<String, Object> result = integrityService.batchDeleteMissingFilesResult(fileIds, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("批量删除缺失文件失败", e);
            return R.fail("批量删除缺失文件失败: " + e.getMessage());
        }
    }

    /**
     * 重新生成文件
     * POST /admin/file_integrity/regenerate
     */
    @PostMapping("/regenerate")
    public R<?> regenerateFile(@RequestParam Long fileId) {
        if (!isAdminOperator()) {
            return R.fail("无权限执行重新生成（仅管理员可用）");
        }
        try {
            String userId = org.flowengine.common.satoken.utils.LoginHelper.getUserIdStr();
            boolean success = integrityService.regenerateSystemFile(fileId, userId);
            return R.ok(success);
        } catch (Exception e) {
            log.error("重新生成文件失败", e);
            return R.fail("重新生成文件失败: " + e.getMessage());
        }
    }

    /**
     * 重建历史数据
     * POST /admin/file_integrity/rebuildHistorical
     */
    @PostMapping("/rebuildHistorical")
    public R<?> rebuildHistorical(@RequestParam Long fileId) {
        if (!isAdminOperator()) {
            return R.fail("无权限执行重建历史数据（仅管理员可用）");
        }
        try {
            String userId = org.flowengine.common.satoken.utils.LoginHelper.getUserIdStr();
            Map<String, Object> result = integrityService.rebuildHistoricalDataResult(fileId, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("重建历史数据失败", e);
            return R.fail("重建历史数据失败: " + e.getMessage());
        }
    }

    /**
     * 强制重建历史数据
     * POST /admin/file_integrity/forceRebuildHistorical
     */
    @PostMapping("/forceRebuildHistorical")
    public R<?> forceRebuildHistorical(@RequestBody Map<String, Object> params) {
        if (!isAdminOperator()) {
            return R.fail("无权限执行强制重建（仅管理员可用）");
        }
        try {
            Long fileId = Long.parseLong(String.valueOf(params.get("fileId")));
            String origUrl = (String) params.get("origUrl");
            Map<String, Object> result = integrityService.forceRebuildHistoricalDataResult(fileId, origUrl);
            return R.ok(result);
        } catch (Exception e) {
            log.error("强制重建历史数据失败", e);
            return R.fail("强制重建历史数据失败: " + e.getMessage());
        }
    }

    /**
     * 8，配套前端 library.vue handleCleanOrphaned）。
     * 复用既有 FeFileIntegrityService.cleanOrphanedRecords（分批扫描，无 10000 上限），
     * 非新增业务，仅补齐控制器缺口。
     * POST /admin/file_integrity/cleanOrphaned
     * @param params { days: 距今多少天以上视为孤立，默认 30 }
     */
    @PostMapping("/cleanOrphaned")
    public R<?> cleanOrphaned(@RequestBody Map<String, Object> params) {
        if (!isAdminOperator()) {
            return R.fail("无权限执行清理孤立记录（仅管理员可用）");
        }
        try {
            int days = params.containsKey("days") ? Integer.parseInt(String.valueOf(params.get("days"))) : 30;
            int count = integrityService.cleanOrphanedRecords(days);
            return R.ok(count);
        } catch (Exception e) {
            log.error("清理孤立记录失败", e);
            return R.fail("清理孤立记录失败: " + e.getMessage());
        }
    }
}