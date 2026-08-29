package org.flowengine.filemanager.web.admin;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.filemanager.application.filemanager.service.FeFileIntegrityService;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * 20260407-文件完整性检查兼容Controller
 * 兼容j前端API路径：/admin/file_integrity/*
 */
@Slf4j
@RestController
@RequestMapping("/admin/file_integrity")
public class AdminFileIntegrityController {

    private final FeFileIntegrityService integrityService;

    public AdminFileIntegrityController(FeFileIntegrityService integrityService) {
        this.integrityService = integrityService;
    }

    /**
     * 检查文件完整性
     * POST /admin/file_integrity/check
     */
    @PostMapping("/check")
    public R<?> checkIntegrity(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(org.flowengine.common.satoken.utils.LoginHelper.getUserId());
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
        try {
            String userId = String.valueOf(org.flowengine.common.satoken.utils.LoginHelper.getUserId());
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
        try {
            String userId = String.valueOf(org.flowengine.common.satoken.utils.LoginHelper.getUserId());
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
        try {
            String userId = String.valueOf(org.flowengine.common.satoken.utils.LoginHelper.getUserId());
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
}