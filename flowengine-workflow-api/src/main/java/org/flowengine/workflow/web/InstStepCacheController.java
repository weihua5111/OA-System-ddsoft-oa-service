package org.flowengine.workflow.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.UserCacheService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 步骤缓存控制器
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/inststep")
@Tag(name = "步骤缓存管理", description = "用户缓存相关接口")
public class InstStepCacheController {

    private final UserCacheService userCacheService;

    /**
     * 清除用户缓存
     * 前端调用: POST /inststep/clearUserCache
     */
    @PostMapping("/clearUserCache")
    @Operation(summary = "清除用户缓存", description = "清除用户相关的缓存")
    public R<Void> clearUserCache(
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        log.info("清除用户缓存: userId={}", userId);
        userCacheService.clearUserCache(userId);
        return R.ok();
    }
}
