package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileIntegrityService;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ✅ 20260604-100%对齐：文件完整性检查 Controller
 * API路径：/admin/file_integrity_check/* (避免与 AdminFileManagerController 冲突)
 * 
 * API路径100%对齐j系统（oa-jeespring）：
 * - /admin/file_integrity_check/checkFileIntegrity - 检查完整性 (GET)
 * - /admin/file_integrity_check/batchDeleteMissingFiles - 批量删除缺失文件
 * - /admin/file_integrity_check/regenerateSystemFile - 重新生成文件
 * - /admin/file_integrity_check/rebuildHistoricalExcelFileById - 重建历史数据
 * - /admin/file_integrity_check/forceRebuildHistoricalExcelFileById - 强制重建历史数据
 * 
 * 返回结构100%对齐j系统：
 * - checkFileIntegrity: { existingFiles, missingFiles }
 * - batchDeleteMissingFiles: { successCount }
 */
@Slf4j
@RestController
@RequestMapping("/admin/file_integrity_check")
public class FileIntegrityController {

    private final FeFileIntegrityService integrityService;

    public FileIntegrityController(FeFileIntegrityService integrityService) {
        this.integrityService = integrityService;
    }

    /**
     * ✅ R2-C 审计 C-14：文件完整性检查/修复属运维管理操作，仅超管/租户管理员可触发
     * （沿用本模块 LoginHelper 管理员判定口径，不新增未注册权限点）。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    /**
     * ✅ 20260604-100%对齐：检查文件完整性
     * j系统路径：GET /admin/file_manager/checkFileIntegrity?parentPath=xxx
     * 返回结构：{ existingFiles: [...], missingFiles: [...] }
     */
    @GetMapping("/checkFileIntegrity")
    public R<?> checkFileIntegrity(@RequestParam(required = false) String parentPath) {
        if (!isAdminOperator()) {
            return R.fail("无权限执行文件完整性检查（仅管理员可用）");
        }
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = integrityService.checkFileIntegrityFull(parentPath, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("检查文件完整性失败", e);
            return R.fail("检查失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：批量删除缺失文件记录
     * j系统路径：POST /admin/file_manager/batchDeleteMissingFiles
     * j系统参数：data: [fileId1, fileId2, ...] - 直接传数组
     * 返回结构：{ successCount: number }
     */
    @PostMapping("/batchDeleteMissingFiles")
    public R<?> batchDeleteMissingFiles(@RequestBody List<Long> fileIds) {
        if (!isAdminOperator()) {
            return R.fail("无权限执行批量删除（仅管理员可用）");
        }
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = integrityService.batchDeleteMissingFilesResult(fileIds, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("删除缺失文件失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：重新生成系统文件
     * j系统路径：POST /admin/file_manager/regenerateSystemFile?fileId=xxx
     * 返回结构：{ success: true/false }
     */
    @PostMapping("/regenerateSystemFile")
    public R<?> regenerateSystemFile(@RequestParam Long fileId) {
        if (!isAdminOperator()) {
            return R.fail("无权限执行重新生成（仅管理员可用）");
        }
        try {
            String userId = LoginHelper.getUserIdStr();
            boolean success = integrityService.regenerateSystemFile(fileId, userId);
            Map<String, Object> result = new HashMap<>();
            result.put("success", success);
            return R.ok(result);
        } catch (Exception e) {
            log.error("重新生成文件失败", e);
            return R.fail("重新生成失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：重建历史Excel文件
     * j系统路径：POST /admin/file_manager/rebuildHistoricalExcelFileById?fileId=xxx
     * 返回结构：{ successCount: number }
     */
    @PostMapping("/rebuildHistoricalExcelFileById")
    public R<?> rebuildHistoricalExcelFileById(@RequestParam Long fileId) {
        if (!isAdminOperator()) {
            return R.fail("无权限执行重建历史数据（仅管理员可用）");
        }
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = integrityService.rebuildHistoricalDataResult(fileId, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("重建Excel文件失败", e);
            return R.fail("重建失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：强制重建历史Excel文件
     * j系统路径：POST /admin/file_manager/forceRebuildHistoricalExcelFileById
     * j系统参数：data: { fileId: xxx }
     * j系统流程：先调用jeespring创建空白文件，再调用flowsvc重建历史数据
     * 返回结构：{ successCount: number }
     */
    @PostMapping("/forceRebuildHistoricalExcelFileById")
    public R<?> forceRebuildHistoricalExcelFileById(@RequestBody Map<String, Object> params) {
        if (!isAdminOperator()) {
            return R.fail("无权限执行强制重建（仅管理员可用）");
        }
        try {
            String userId = LoginHelper.getUserIdStr();
            Long fileId = ((Number) params.get("fileId")).longValue();
            Map<String, Object> result = integrityService.forceRebuildHistoricalDataResult(fileId, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("强制重建Excel文件失败", e);
            return R.fail("强制重建失败: " + e.getMessage());
        }
    }

    // ==================== flowsvc集成API ====================

    /**
     * ✅ 20260604-100%对齐：调用flowsvc重建历史数据
     * j系统前端直接调用：baseURL: '/flowhost', url: '/rebuild/historicalData/rebuildByOrigUrl'
     * 请求参数：origUrl
     */
    @PostMapping("/rebuildByOrigUrl")
    public R<?> rebuildByOrigUrl(@RequestBody Map<String, Object> params) {
        if (!isAdminOperator()) {
            return R.fail("无权限执行重建（仅管理员可用）");
        }
        try {
            String origUrl = (String) params.get("origUrl");
            Map<String, Object> result = integrityService.rebuildByOrigUrl(origUrl);
            return R.ok(result);
        } catch (Exception e) {
            log.error("flowsvc重建历史数据失败", e);
            return R.fail("重建失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：重置流程重建记录
     * 用于新检查开始时重置，避免重复调用flowsvc
     */
    @PostMapping("/resetFlowRebuiltSet")
    public R<?> resetFlowRebuiltSet() {
        if (!isAdminOperator()) {
            return R.fail("无权限执行重置（仅管理员可用）");
        }
        try {
            integrityService.resetFlowRebuiltSet();
            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            return R.ok(result);
        } catch (Exception e) {
            log.error("重置失败", e);
            return R.fail("重置失败: " + e.getMessage());
        }
    }

    // ==================== 以下为保留的旧API（可能还有使用） ====================

    /**
     * @deprecated 使用 /checkFileIntegrity (GET)
     */
    @PostMapping("/check")
    public R<?> check(@RequestBody Map<String, Object> params) {
        return checkFileIntegrity((String) params.get("parentPath"));
    }

    /**
     * @deprecated 使用 /batchDeleteMissingFiles (POST with array body)
     */
    @DeleteMapping("/delete-missing")
    public R<?> deleteMissing(@RequestBody Map<String, Object> params) {
        @SuppressWarnings("unchecked")
        List<Long> fileIds = (List<Long>) params.get("missingFileIds");
        return batchDeleteMissingFiles(fileIds);
    }

    /**
     * @deprecated 使用 /rebuildHistoricalExcelFileById
     */
    @PostMapping("/rebuild-excel")
    public R<?> rebuildExcel(@RequestBody Map<String, Object> params) {
        Long fileId = ((Number) params.get("fileId")).longValue();
        return rebuildHistoricalExcelFileById(fileId);
    }

    /**
     * @deprecated 使用 /fe/file/integrity/rebuild-by-fileId
     */
    @PostMapping("/rebuild-by-fileId")
    public R<?> rebuildByFileId(@RequestBody Map<String, Object> params) {
        try {
            Long fileId = ((Number) params.get("fileId")).longValue();
            Map<String, Object> result = integrityService.rebuildHistoricalDataByFileId(fileId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("重建历史数据失败", e);
            return R.fail("重建失败: " + e.getMessage());
        }
    }
}
