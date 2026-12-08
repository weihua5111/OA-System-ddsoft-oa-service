package org.flowengine.workflow.web;

import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.NotificationApplicationService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 通知控制器
 * 提供待办通知、催办通知、抄送通知的管理接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/notification", "/workflow/workflow/notification"})
@Tag(name = "通知管理", description = "待办通知、催办通知、抄送通知的管理接口")
@SaCheckLogin
public class NotificationController {

    private final NotificationApplicationService notificationApplicationService;

    /**
     * 获取通知列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取通知列表", description = "获取用户的通知列表")
    public R<Map<String, Object>> getNotifications(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "阅读状态") @RequestParam(required = false) String readStatus) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("获取通知列表: userId={}, page={}, size={}, readStatus={}", userId, page, size, readStatus);
        List<Map<String, Object>> notifications = notificationApplicationService.getNotificationList(userId, page, size, readStatus);
        return R.ok(Map.of("list", notifications, "total", notifications.size(), "page", page, "size", size));
    }

    @GetMapping("/unread")
    @Operation(summary = "获取未读通知列表")
    public R<Map<String, Object>> unread(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        String userId = StpUtil.getLoginIdAsString();
        List<Map<String, Object>> notifications = notificationApplicationService.getNotificationList(userId, page, size, "UNREAD");
        return R.ok(Map.of("list", notifications, "total", notifications.size(), "page", page, "size", size));
    }

    /**
     * 获取未读通知数量
     */
    @GetMapping("/unread/count")
    @Operation(summary = "获取未读数量", description = "获取用户各类型通知的未读数量")
    public R<Long> getUnreadCount() {
        String userId = StpUtil.getLoginIdAsString();
        log.info("获取未读通知数量: userId={}", userId);
        return R.ok(notificationApplicationService.getUnreadCount(userId));
    }

    /**
     * 标记通知为已读
     */
    @PostMapping("/read")
    @Operation(summary = "标记已读", description = "将指定通知标记为已读")
    public R<Void> markAsRead(
            @Parameter(description = "通知ID") @RequestParam String notificationId) {
        // 归属校验用登录态 userId，防枚举 ID 标记他人通知已读
        String userId = StpUtil.getLoginIdAsString();
        log.info("标记通知为已读: notificationId={}", notificationId);
        notificationApplicationService.markAsRead(notificationId, userId);
        return R.ok("success");
    }

    /**
     * 批量标记已读
     */
    @PostMapping("/read/all")
    @Operation(summary = "批量标记已读", description = "将用户的所有通知标记为已读")
    public R<Void> markAllAsRead() {
        String userId = StpUtil.getLoginIdAsString();
        log.info("批量标记已读: userId={}", userId);
        notificationApplicationService.markAllAsRead(userId);
        return R.ok("success");
    }

    @PostMapping("/read/batch")
    @Operation(summary = "批量标记指定通知已读")
    public R<Map<String, Object>> markBatchAsRead(@RequestBody Map<String, Object> data) {
        Object ids = data.get("notificationIds");
        if (ids == null) {
            ids = data.get("ids");
        }
        if (!(ids instanceof List<?>)) {
            return R.fail("通知ID列表不能为空");
        }
        int count = 0;
        String userId = StpUtil.getLoginIdAsString();
        for (Object id : (List<?>) ids) {
            if (id != null) {
                notificationApplicationService.markAsRead(String.valueOf(id), userId);
                count++;
            }
        }
        return R.ok(Map.of("success", true, "count", count));
    }

    @PostMapping("/delete")
    @Operation(summary = "删除通知(兼容)")
    public R<Void> deleteNotification(@RequestParam String notificationId) {
        // 归属校验用登录态 userId，防枚举 ID 删除他人通知
        notificationApplicationService.deleteNotification(notificationId, StpUtil.getLoginIdAsString());
        return R.ok("success");
    }

    @PostMapping("/delete/batch")
    @Operation(summary = "批量删除通知(兼容)")
    public R<Map<String, Object>> deleteBatch(@RequestBody Map<String, Object> data) {
        Object ids = data.get("notificationIds");
        if (ids == null) {
            ids = data.get("ids");
        }
        if (!(ids instanceof List<?>)) {
            return R.fail("通知ID列表不能为空");
        }
        int count = 0;
        String userId = StpUtil.getLoginIdAsString();
        for (Object id : (List<?>) ids) {
            if (id != null) {
                notificationApplicationService.deleteNotification(String.valueOf(id), userId);
                count++;
            }
        }
        return R.ok(Map.of("success", true, "count", count));
    }

    @GetMapping("/filter")
    @Operation(summary = "按类型过滤通知(兼容)")
    public R<Map<String, Object>> filter(
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String readStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        String userId = StpUtil.getLoginIdAsString();
        List<Map<String, Object>> notifications = notificationApplicationService.getNotificationListByType(userId, eventType, readStatus, page, size);
        return R.ok(Map.of("list", notifications, "total", notifications.size(), "page", page, "size", size, "eventType", eventType));
    }

    /**
     * 订阅动作
     */
    @PostMapping("/subscribe")
    @Operation(summary = "订阅动作", description = "订阅或取消订阅流程实例通知")
    public R<Void> subscribe(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "是否订阅") @RequestParam boolean subscribe) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("订阅动作: instId={}, userId={}, subscribe={}", instId, userId, subscribe);
        notificationApplicationService.subscribe(instId, userId, subscribe);
        return R.ok("success");
    }
}
