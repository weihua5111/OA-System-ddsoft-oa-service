package org.flowengine.filemanager.web.filemanager;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileUserRecordService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;

/**
 * ✅ 20260604-100%对齐：用户文件记录 Controller
 * API路径：/admin/file_record/* (避免与 AdminFileManagerController 冲突)
 * 返回结构与j系统完全一致：{rows: [...]}
 */
@Slf4j
@Validated
@Tag(name = "用户文件记录", description = "常用文件、最近访问、收藏等用户文件记录相关接口")
@RestController
@RequestMapping("/admin/file_record")
public class FeFileUserRecordController {

    private final FeFileUserRecordService userRecordService;

    public FeFileUserRecordController(FeFileUserRecordService userRecordService) {
        this.userRecordService = userRecordService;
    }

    // ==================== 最近访问 ====================

    /**
     * ✅ 20260604-100%对齐：获取最近访问文件列表
     * j系统路径：/admin/file_manager/getFileUserRecently
     * 返回结构：{rows: [...], total: number}
     */
    @Operation(summary = "获取最近访问文件", description = "获取当前用户的最近访问文件列表")
    @GetMapping("/getFileUserRecently")
    public R<Map<String, Object>> getFileUserRecently() {
        try {
            String userId = LoginHelper.getUserIdStr();
            log.info("[获取最近访问] userId={}", userId);
            return R.ok(userRecordService.findRecentFilesWithRows(userId));
        } catch (Exception e) {
            log.error("[获取最近访问] 失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：添加最近访问记录
     * j系统路径：/admin/file_manager/addFileUserRecently
     * 参数：fileId
     */
    @Operation(summary = "添加最近访问记录", description = "记录用户访问文件")
    @GetMapping("/addFileUserRecently")
    public R<Void> addFileUserRecently(
            @Parameter(description = "文件ID", required = true)
            @RequestParam @NotNull(message = "文件ID不能为空") Long fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            log.info("[添加最近访问] userId={}, fileId={}", userId, fileId);
            userRecordService.recordAccess(userId, fileId);
            return R.ok();
        } catch (Exception e) {
            log.error("[添加最近访问] 失败: fileId={}", fileId, e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    // ==================== 常用文件 ====================

    /**
     * ✅ 20260604-100%对齐：获取常用文件列表
     * j系统路径：/admin/file_manager/getFileInCommonUse
     * 返回结构：{rows: [...], total: number}
     */
    @Operation(summary = "获取常用文件列表", description = "获取当前用户的常用文件列表")
    @GetMapping("/getFileInCommonUse")
    public R<Map<String, Object>> getFileInCommonUse() {
        try {
            String userId = LoginHelper.getUserIdStr();
            log.info("[获取常用文件] userId={}", userId);
            return R.ok(userRecordService.findCommonUseFilesWithRows(userId));
        } catch (Exception e) {
            log.error("[获取常用文件] 失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：添加常用文件
     * j系统路径：/admin/file_manager/addFileInCommonUse
     * 参数：fileId, type (type=2 表示常用)
     */
    @Operation(summary = "添加常用文件", description = "将文件添加到常用文件列表")
    @GetMapping("/addFileInCommonUse")
    public R<Void> addFileInCommonUse(
            @Parameter(description = "文件ID", required = true)
            @RequestParam @NotNull(message = "文件ID不能为空") Long fileId,
            @Parameter(description = "类型: 2-常用", required = true)
            @RequestParam(defaultValue = "2") Integer type) {
        try {
            String userId = LoginHelper.getUserIdStr();
            log.info("[添加常用文件] userId={}, fileId={}, type={}", userId, fileId, type);
            userRecordService.addToCommonUse(userId, fileId);
            return R.ok();
        } catch (Exception e) {
            log.error("[添加常用文件] 失败: fileId={}", fileId, e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    // ==================== 收藏文件 ====================

    /**
     * ✅ 20260604-100%对齐：获取收藏文件列表
     * j系统路径：/admin/file_manager/getFileInCollect
     * 返回结构：{rows: [...], total: number}
     */
    @Operation(summary = "获取收藏文件列表", description = "获取当前用户的收藏文件列表")
    @GetMapping("/getFileInCollect")
    public R<Map<String, Object>> getFileInCollect() {
        try {
            String userId = LoginHelper.getUserIdStr();
            log.info("[获取收藏文件] userId={}", userId);
            return R.ok(userRecordService.findFavoriteFilesWithRows(userId));
        } catch (Exception e) {
            log.error("[获取收藏文件] 失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：添加收藏文件
     * j系统路径：/admin/file_manager/addFileInCollect
     * 参数：fileId, type (type=1 表示收藏)
     */
    @Operation(summary = "添加收藏文件", description = "将文件添加到收藏列表")
    @GetMapping("/addFileInCollect")
    public R<Void> addFileInCollect(
            @Parameter(description = "文件ID", required = true)
            @RequestParam @NotNull(message = "文件ID不能为空") Long fileId,
            @Parameter(description = "类型: 1-收藏", required = true)
            @RequestParam(defaultValue = "1") Integer type) {
        try {
            String userId = LoginHelper.getUserIdStr();
            log.info("[添加收藏] userId={}, fileId={}, type={}", userId, fileId, type);
            userRecordService.addToFavorite(userId, fileId);
            return R.ok();
        } catch (Exception e) {
            log.error("[添加收藏] 失败: fileId={}", fileId, e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    // ==================== 兼容性接口（保留原API以支持前端现有代码） ====================

    /**
     * 兼容性接口：分页获取最近访问文件
     * 前端使用的旧路径
     */
    @GetMapping("/recent")
    public R<Map<String, Object>> getRecentFiles(
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(userRecordService.findRecentFiles(userId, pageNo, pageSize));
        } catch (Exception e) {
            log.error("[获取最近访问] 失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20261115-chenweihua：帮文库【记录-阅读记录】分页接口。
     *
     * <p>与 /recent（最近使用：满 3 次才收录、按次数排序）口径不同：
     * 这里是读过就算、按最近阅读时间倒序的全量阅读流水。
     * 收藏记录 tab 复用下方已有的 /favorite 分页接口，不另开新接口。</p>
     */
    @Operation(summary = "阅读记录分页", description = "当前用户的阅读记录，按最近阅读时间倒序（读过即记录，无次数阈值）")
    @GetMapping("/reading")
    public R<Map<String, Object>> getReadingFiles(
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(userRecordService.findReadingFiles(userId, pageNo, pageSize));
        } catch (Exception e) {
            log.error("[获取阅读记录] 失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 兼容性接口：分页获取常用文件
     * 前端使用的旧路径
     */
    @GetMapping("/common-use")
    public R<Map<String, Object>> getCommonUseFiles(
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(userRecordService.findCommonUseFiles(userId, pageNo, pageSize));
        } catch (Exception e) {
            log.error("[获取常用文件] 失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 兼容性接口：分页获取收藏文件
     * 前端使用的旧路径
     */
    @GetMapping("/favorite")
    public R<Map<String, Object>> getFavoriteFiles(
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(userRecordService.findFavoriteFiles(userId, pageNo, pageSize));
        } catch (Exception e) {
            log.error("[获取收藏文件] 失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 兼容性接口：添加收藏
     */
    @PostMapping("/favorite/add")
    public R<Void> addFavorite(
            @RequestParam @NotNull(message = "文件ID不能为空") Long fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            userRecordService.addToFavorite(userId, fileId);
            return R.ok();
        } catch (Exception e) {
            log.error("[添加收藏] 失败: fileId={}", fileId, e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 兼容性接口：移除收藏
     */
    @PostMapping("/favorite/remove")
    public R<Void> removeFavorite(
            @RequestParam @NotNull(message = "文件ID不能为空") Long fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            userRecordService.removeFromFavorite(userId, fileId);
            return R.ok();
        } catch (Exception e) {
            log.error("[移除收藏] 失败: fileId={}", fileId, e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：获取收藏ID列表（用于前端判断是否已收藏）
     * 返回收藏文件的ID列表
     */
    @GetMapping("/favorite/ids")
    public R<Map<String, Object>> getFavoriteIds() {
        try {
            String userId = LoginHelper.getUserIdStr();
            List<Long> ids = userRecordService.findFavoriteFileIds(userId);
            return R.ok(Map.of("rows", ids));
        } catch (Exception e) {
            log.error("[获取收藏ID列表] 失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 兼容性接口：添加常用文件
     */
    @PostMapping("/common-use/add")
    public R<Void> addCommonUse(
            @RequestParam @NotNull(message = "文件ID不能为空") Long fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            userRecordService.addToCommonUse(userId, fileId);
            return R.ok();
        } catch (Exception e) {
            log.error("[添加常用文件] 失败: fileId={}", fileId, e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 兼容性接口：移除常用文件
     */
    @PostMapping("/common-use/remove")
    public R<Void> removeCommonUse(
            @RequestParam @NotNull(message = "文件ID不能为空") Long fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            userRecordService.removeFromCommonUse(userId, fileId);
            return R.ok();
        } catch (Exception e) {
            log.error("[移除常用文件] 失败: fileId={}", fileId, e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：获取常用文件ID列表（用于前端判断是否已添加到常用）
     * 返回常用文件的ID列表
     */
    @GetMapping("/common-use/ids")
    public R<Map<String, Object>> getCommonUseIds() {
        try {
            String userId = LoginHelper.getUserIdStr();
            List<Long> ids = userRecordService.findCommonUseFileIds(userId);
            return R.ok(Map.of("rows", ids));
        } catch (Exception e) {
            log.error("[获取常用文件ID列表] 失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }
}
