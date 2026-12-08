package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImBlacklistService;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * IM 用户黑名单Controller。
 * <p>所有接口只操作「当前登录用户」的黑名单，前端不传自己的ID。
 * 20261206-chenweihua
 */
@Slf4j
@Tag(name = "IM黑名单", description = "拉黑 / 解除拉黑 / 拉黑状态查询")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/blacklist")
public class ImBlacklistController {

    private final ImBlacklistService blacklistService;

    @SaCheckLogin
    @PostMapping("/add")
    @Operation(summary = "拉黑用户", description = "拉黑后对方发给我的单聊消息会被拒收")
    public R<Void> add(@Parameter(description = "被拉黑用户ID") @RequestParam String targetUserId) {
        try {
            blacklistService.add(targetUserId);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[Blacklist] 拉黑失败: targetUserId={}, err={}", targetUserId, e.getMessage());
            return R.fail(e.getMessage());
        }
    }

    @SaCheckLogin
    @DeleteMapping("/remove")
    @Operation(summary = "解除拉黑", description = "重复调用不会报错")
    public R<Void> remove(@Parameter(description = "被解除拉黑的用户ID") @RequestParam String targetUserId) {
        try {
            blacklistService.remove(targetUserId);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[Blacklist] 解除拉黑失败: targetUserId={}, err={}", targetUserId, e.getMessage());
            return R.fail(e.getMessage());
        }
    }

    @SaCheckLogin
    @GetMapping("/check")
    @Operation(summary = "拉黑状态", description = "当前用户是否已拉黑目标用户")
    public R<Boolean> check(@Parameter(description = "目标用户ID") @RequestParam String targetUserId) {
        try {
            return R.ok(blacklistService.isBlocked(targetUserId));
        } catch (Exception e) {
            log.error("[Blacklist] 查询拉黑状态失败: targetUserId={}, err={}", targetUserId, e.getMessage());
            return R.fail(e.getMessage());
        }
    }
}
