package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImSysMessageApplicationService;
import org.flowengine.application.im.dto.SysMessageDTO;
import org.flowengine.common.result.R;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 20260426-陈伟华-IM系统消息Controller
 * <p>
 * 高性能版系统消息接口 (/fe/im/sysmsg/*)
 * 对齐前端 API：
 * - /fe/im/sysmsg/list        - 获取系统消息列表
 * - /fe/im/sysmsg/unread     - 获取未读数
 * - /fe/im/sysmsg/read       - 标记已读
 * - /fe/im/sysmsg/readAll    - 全部已读
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Tag(name = "IM系统消息接口", description = "系统消息：列表、未读、已读")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/sysmsg")
public class ImSysMessageController {

    private final ImSysMessageApplicationService sysMessageService;
    private final ImSecurityUtil securityUtil;

    /**
     * 获取系统消息列表
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "获取系统消息列表", description = "获取当前用户的系统消息列表")
    public R<List<SysMessageDTO>> getSysMessages() {
        try {
            String userId = securityUtil.getCurrentUserIdString();
            if (userId == null || userId.isEmpty()) {
                return R.ok(List.of());
            }
            List<SysMessageDTO> messages = sysMessageService.getSysMessages(userId);
            return R.ok(messages);
        } catch (Exception e) {
            log.error("[SysMsg] 获取系统消息失败: {}", e.getMessage());
            return R.fail("获取系统消息失败");
        }
    }

    /**
     * 获取系统消息未读数
     */
    @SaCheckLogin
    @GetMapping("/unread")
    @Operation(summary = "获取未读数", description = "获取当前用户系统消息的未读数量")
    public R<Long> getUnreadCount() {
        try {
            String userId = securityUtil.getCurrentUserIdString();
            if (userId == null || userId.isEmpty()) {
                return R.ok(0L);
            }
            long count = sysMessageService.getUnreadCount(userId);
            return R.ok(count);
        } catch (Exception e) {
            log.error("[SysMsg] 获取未读数失败: {}", e.getMessage());
            return R.fail("获取未读数失败");
        }
    }

    /**
     * 标记系统消息已读
     */
    @SaCheckLogin
    @PostMapping("/read")
    @Operation(summary = "标记已读", description = "标记指定系统消息为已读")
    public R<Void> markAsRead(
            @Parameter(description = "消息ID") @RequestParam String msgId) {
        try {
            sysMessageService.markAsRead(msgId);
            return R.ok();
        } catch (Exception e) {
            log.error("[SysMsg] 标记已读失败: {}", e.getMessage());
            return R.fail("标记已读失败");
        }
    }

    /**
     * 标记所有系统消息已读
     */
    @SaCheckLogin
    @PostMapping("/readAll")
    @Operation(summary = "全部已读", description = "标记所有系统消息为已读")
    public R<Void> markAllAsRead() {
        try {
            String userId = securityUtil.getCurrentUserIdString();
            if (userId == null || userId.isEmpty()) {
                return R.fail("用户未登录");
            }
            sysMessageService.markAllAsRead(userId);
            return R.ok();
        } catch (Exception e) {
            log.error("[SysMsg] 全部已读失败: {}", e.getMessage());
            return R.fail("全部已读失败");
        }
    }
}
