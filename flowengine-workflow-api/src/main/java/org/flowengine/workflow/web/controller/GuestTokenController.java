package org.flowengine.workflow.web.controller;

import cn.hutool.core.util.StrUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.security.GuestTokenService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 访客Token控制器 *
 * API前缀: /guest
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/guest")
@Tag(name = "访客Token管理", description = "访客访问Token相关接口")
@SaCheckLogin
public class GuestTokenController {

    private final GuestTokenService guestTokenService;

    /**
     * 生成访客Token
     * 对应旧方法：UserTokenUtil.getYouKe()
     *
     * @param source 来源系统
     * @param expireMinutes 有效期（分钟）
     */
    @PostMapping("/token/generate")
    @Operation(summary = "生成访客Token", description = "为外部系统访客生成访问Token")
    public R<GuestTokenService.GuestTokenInfo> generateToken(
            @Parameter(description = "来源系统") @RequestParam(required = false) String source,
            @Parameter(description = "有效期（分钟），上限 480") @RequestParam(required = false) Long expireMinutes) {
        log.info("生成访客Token: source={}, expireMinutes={}", source, expireMinutes);
        GuestTokenService.GuestTokenInfo tokenInfo = guestTokenService.generateToken(source, expireMinutes);
        // 安全：仅记录 Token 前10位用于追踪，不记录完整 Token
        log.debug("访客Token生成成功: tokenPrefix={}...", StrUtil.sub(tokenInfo.getToken(), 0, 10));
        return R.ok(tokenInfo);
    }

    /**
     * 验证访客Token
     */
    @PostMapping("/token/validate")
    @Operation(summary = "验证访客Token", description = "验证访客Token是否有效")
    public R<Boolean> validateToken(
            @Parameter(description = "访客Token") @RequestParam String token) {
        // 安全：仅记录 Token 前10位
        log.debug("验证访客Token: tokenPrefix={}...", StrUtil.sub(token, 0, 10));
        boolean valid = guestTokenService.validateToken(token);
        return R.ok(valid);
    }

    /**
     * 获取访客信息
     */
    @GetMapping("/token/info")
    @Operation(summary = "获取访客信息", description = "获取访客Token的详细信息")
    public R<GuestTokenService.GuestTokenInfo> getGuestInfo(
            @Parameter(description = "访客Token") @RequestParam String token) {
        // 安全：仅记录 Token 前10位
        log.debug("获取访客信息: tokenPrefix={}...", StrUtil.sub(token, 0, 10));
        GuestTokenService.GuestTokenInfo info = guestTokenService.getGuestInfo(token);
        return R.ok(info);
    }

    /**
     * 刷新Token有效期
     */
    @PostMapping("/token/refresh")
    @Operation(summary = "刷新Token有效期", description = "刷新访客Token的有效期")
    public R<Void> refreshToken(
            @Parameter(description = "访客Token") @RequestParam String token,
            @Parameter(description = "新的有效期（分钟）") @RequestParam(required = false) Long expireMinutes) {
        // 安全：仅记录 Token 前10位
        log.debug("刷新Token有效期: tokenPrefix={}..., expireMinutes={}", StrUtil.sub(token, 0, 10), expireMinutes);
        boolean success = guestTokenService.refreshToken(token, expireMinutes);
        if (success) {
            return R.ok("success");
        } else {
            return R.fail("Token不存在或已过期");
        }
    }

    /**
     * 注销访客Token
     */
    @PostMapping("/token/logout")
    @Operation(summary = "注销访客Token", description = "注销访客Token")
    public R<Void> logout(
            @Parameter(description = "访客Token") @RequestParam String token) {
        // 安全：仅记录 Token 前10位
        log.debug("注销访客Token: tokenPrefix={}...", StrUtil.sub(token, 0, 10));
        boolean success = guestTokenService.logout(token);
        if (success) {
            return R.ok("success");
        } else {
            return R.fail("Token不存在");
        }
    }

    /**
     * 获取活跃访客统计
     */
    @GetMapping("/stats")
    @Operation(summary = "获取活跃访客统计", description = "获取当前活跃访客的统计信息")
    public R<Map<String, Object>> getStats() {
        Map<String, Object> stats = Map.of(
                "activeCount", guestTokenService.getActiveGuestCount(),
                "activeSessions", guestTokenService.getActiveSessions()
        );
        return R.ok(stats);
    }
}
