package org.flowengine.adapter.controller.notification;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.adapter.controller.BaseControllerAdapter;
import org.flowengine.adapter.dto.NotificationDTO;
import org.flowengine.adapter.dto.NotificationListDTO;
import org.flowengine.adapter.dto.NotificationQueryDTO;
import org.flowengine.adapter.dto.UnreadCountDTO;
import org.flowengine.adapter.service.INotificationAppService;
import org.springframework.web.bind.annotation.*;

/**
 * 用户通知 Controller 适配器
 *
 * 六边形架构设计：
 * - 位于 flowengine-adapter 模块的 controller 包
 * - 作为 HTTP 输入适配器，将 HTTP 请求转换为应用服务调用
 * - 只负责参数接收、校验、调用、返回，不含业务逻辑
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/system/notification")
@Tag(name = "用户通知", description = "用户通知管理接口")
public class NotificationControllerAdapter extends BaseControllerAdapter {

    private final INotificationAppService notificationAppService;

    /**
     * 获取我的通知列表
     *
     * @param query 查询参数
     * @return 通知列表
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "获取我的通知列表", description = "分页查询当前用户的通知列表")
    public R<NotificationListDTO> getNotificationList(NotificationQueryDTO query) {
        Long userId = getCurrentUserId();
        log.debug("获取通知列表，用户ID: {}", userId);
        return ok(notificationAppService.getNotificationList(String.valueOf(userId), query));
    }

    /**
     * 获取未读通知数量
     *
     * @return 未读数量
     */
    @SaCheckLogin
    @GetMapping("/unread")
    @Operation(summary = "获取未读通知数量", description = "获取当前用户的未读通知数量")
    public R<UnreadCountDTO> getUnreadCount() {
        Long userId = getCurrentUserId();
        log.debug("获取未读通知数量，用户ID: {}", userId);
        return ok(notificationAppService.getUnreadCount(String.valueOf(userId)));
    }

    /**
     * 标记通知已读
     *
     * @param id 通知ID
     * @return 成功响应
     */
    @SaCheckLogin
    @PostMapping("/read")
    @Operation(summary = "标记通知已读", description = "将指定通知标记为已读")
    public R<Void> markAsRead(
            @Parameter(description = "通知ID") @RequestParam Long id) {
        Long userId = getCurrentUserId();
        log.debug("标记通知已读，通知ID: {}, 用户ID: {}", id, userId);
        notificationAppService.markAsRead(id, String.valueOf(userId));
        return ok();
    }

    /**
     * 全部标记已读
     *
     * @return 成功响应
     */
    @SaCheckLogin
    @PostMapping("/readAll")
    @Operation(summary = "全部标记已读", description = "将所有通知标记为已读")
    public R<Void> markAllAsRead() {
        Long userId = getCurrentUserId();
        log.debug("全部标记已读，用户ID: {}", userId);
        notificationAppService.markAllAsRead(String.valueOf(userId));
        return ok();
    }

    /**
     * 删除通知
     *
     * @param id 通知ID
     * @return 成功响应
     */
    @SaCheckLogin
    @DeleteMapping("/{id}")
    @Operation(summary = "删除通知", description = "删除指定通知")
    public R<Void> deleteNotification(
            @Parameter(description = "通知ID") @PathVariable Long id) {
        Long userId = getCurrentUserId();
        log.debug("删除通知，通知ID: {}, 用户ID: {}", id, userId);
        notificationAppService.deleteNotification(id, String.valueOf(userId));
        return ok();
    }
}