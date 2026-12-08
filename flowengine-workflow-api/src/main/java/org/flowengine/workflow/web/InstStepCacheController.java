package org.flowengine.workflow.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.UserCacheService;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.security.utils.SecurityUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 步骤缓存控制器
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/inststep")
@Tag(name = "步骤缓存管理", description = "用户缓存相关接口")
@SaCheckLogin
public class InstStepCacheController {

    private final UserCacheService userCacheService;

    /**
     * 清除用户缓存
     * 前端调用: POST /inststep/clearUserCache
     */
    @PostMapping("/clearUserCache")
    @Operation(summary = "清除用户缓存", description = "清除用户相关的缓存")
    public R<Void> clearUserCache(
            @Parameter(description = "用户ID（缺省取登录态；显式指定他人仅管理员）") @RequestParam(required = false) String userId) {
        // 缺省清自己缓存；显式传他人 userId 仅管理员，防清他人缓存
        boolean explicit = userId != null && !userId.isBlank();
        if (explicit && !SecurityUtils.isAdmin()) {
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(403, "仅管理员可清除其他用户缓存");
        }
        String target = explicit ? userId : LoginHelper.getUserIdStr();
        log.info("清除用户缓存: userId={}", target);
        userCacheService.clearUserCache(target);
        return R.ok("success");
    }
}
