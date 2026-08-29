package org.flowengine.filemanager.web.filemanager;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileAuthShareService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;

/**
 * 20260428-文件分享给指定用户 Controller
 * 实现：分享文件给指定用户、被分享文件列表
 */
@Slf4j
@Validated
@Tag(name = "文件分享给指定用户", description = "文件分享给指定用户相关接口")
@RestController
@RequestMapping("/fe/file/share")
public class FeFileShareToUserController {

    private final FeFileAuthShareService authShareService;

    public FeFileShareToUserController(FeFileAuthShareService authShareService) {
        this.authShareService = authShareService;
    }

    /**
     * 20260428-分享文件给指定用户
     *
     * @param fileId 文件ID
     * @param userIds 用户ID列表
     * @param permission 权限级别 (1=只读, 2=可下载, 3=可编辑)
     * @return 分享结果
     */
    @Operation(summary = "分享文件给指定用户", description = "将文件分享给指定的用户")
    @PostMapping("/to-user")
    public R<Map<String, Object>> shareToUser(
            @Parameter(description = "文件ID", required = true)
            @RequestParam @NotNull(message = "文件ID不能为空") Long fileId,
            @Parameter(description = "用户ID列表", required = true)
            @RequestBody @NotNull(message = "用户ID列表不能为空") List<Long> userIds,
            @Parameter(description = "权限级别: 1=只读, 2=可下载, 3=可编辑")
            @RequestParam(required = false, defaultValue = "1") Integer permission) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            String userName = LoginHelper.getUsername();
            log.info("[分享给用户] fileId={}, userIds={}, permission={}, operator={}",
                    fileId, userIds, permission, userId);

            Map<String, Object> result = authShareService.shareToUsers(fileId, userIds, permission, userId, userName);
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            log.warn("[分享给用户] 参数错误: {}", e.getMessage());
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[分享给用户] 失败: fileId={}, userIds={}", fileId, userIds, e);
            return R.fail("分享失败: " + e.getMessage());
        }
    }

    /**
     * 20260428-获取分享给我的文件列表
     *
     * @param pageNo 页码
     * @param pageSize 每页数量
     * @return 分享文件列表
     */
    @Operation(summary = "获取分享给我的文件", description = "获取当前用户收到的文件分享列表")
    @GetMapping("/to-me")
    public R<Map<String, Object>> getShareToMeList(
            @Parameter(description = "页码")
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @Parameter(description = "每页数量")
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        String userId = String.valueOf(LoginHelper.getUserId());
        try {
            return R.ok(authShareService.findToMeShareList(userId, pageNo, pageSize));
        } catch (Exception e) {
            log.error("[获取分享给我的文件] 失败: userId={}", userId, e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260428-获取我发起的分享列表
     *
     * @param pageNo 页码
     * @param pageSize 每页数量
     * @return 分享列表
     */
    @Operation(summary = "获取我发起的分享", description = "获取当前用户发起的文件分享列表")
    @GetMapping("/my")
    public R<Map<String, Object>> getMyShareList(
            @Parameter(description = "页码")
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @Parameter(description = "每页数量")
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        String userId = String.valueOf(LoginHelper.getUserId());
        try {
            return R.ok(authShareService.findMyShareList(userId, pageNo, pageSize));
        } catch (Exception e) {
            log.error("[获取我的分享] 失败: userId={}", userId, e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260428-标记分享为已读
     *
     * @param shareId 分享ID
     * @return 操作结果
     */
    @Operation(summary = "标记分享已读", description = "标记收到的分享为已读状态")
    @PostMapping("/read")
    public R<Boolean> markShareRead(
            @Parameter(description = "分享ID", required = true)
            @RequestParam @NotNull(message = "分享ID不能为空") Long shareId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            authShareService.markShareRead(shareId, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("[标记分享已读] 失败: shareId={}", shareId, e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 20260428-获取分享的用户列表
     *
     * @param shareId 分享ID
     * @return 分享用户列表
     */
    @Operation(summary = "获取分享的用户列表", description = "获取某个分享的指定用户列表")
    @GetMapping("/users")
    public R<List<Map<String, Object>>> getShareUsers(
            @Parameter(description = "分享ID", required = true)
            @RequestParam @NotNull(message = "分享ID不能为空") Long shareId) {
        try {
            return R.ok(authShareService.findShareUsers(shareId));
        } catch (Exception e) {
            log.error("[获取分享用户] 失败: shareId={}", shareId, e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-清理无效分享
     * 删除过期的分享和文件已删除的分享
     *
     * @return 清理结果
     */
    @Operation(summary = "清理无效分享", description = "删除过期的分享和文件已删除的分享关联")
    @PostMapping("/clean")
    public R<Map<String, Object>> cleanInvalidShares() {
        try {
            log.info("[清理无效分享] 管理员触发清理");
            Map<String, Object> result = authShareService.deleteInvalidShares();
            return R.ok(result);
        } catch (Exception e) {
            log.error("[清理无效分享] 失败", e);
            return R.fail("清理失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-统计无效分享数量
     *
     * @return 无效分享统计
     */
    @Operation(summary = "统计无效分享", description = "统计过期分享和文件已删除的分享数量")
    @GetMapping("/invalid-count")
    public R<Map<String, Object>> countInvalidShares() {
        try {
            return R.ok(authShareService.countInvalidShares());
        } catch (Exception e) {
            log.error("[统计无效分享] 失败", e);
            return R.fail("统计失败: " + e.getMessage());
        }
    }
}
