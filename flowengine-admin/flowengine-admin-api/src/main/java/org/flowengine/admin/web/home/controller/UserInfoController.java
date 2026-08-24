package org.flowengine.admin.web.home.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.UserInfoDTO;
import org.flowengine.admin.application.home.dto.UserProfileDTO;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

/**
 * 用户信息REST API
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/user")
@Tag(name = "用户信息", description = "用户信息相关接口")
public class UserInfoController {

    private final HomeDashboardAppService homeDashboardAppService;

    /**
     * 获取当前用户信息
     */
    @GetMapping("/info")
    @Operation(summary = "获取当前用户信息", description = "获取当前登录用户的基本信息")
    public R<UserInfoDTO> getUserInfo() {
        log.info("获取当前用户信息");
        UserInfoDTO userInfo = homeDashboardAppService.getUserInfo();
        return R.ok(userInfo);
    }

    /**
     * 获取用户详细资料
     */
    @GetMapping("/profile")
    @Operation(summary = "获取用户详细资料", description = "获取当前登录用户的详细资料")
    public R<UserProfileDTO> getUserProfile() {
        log.info("获取用户详细资料");
        UserProfileDTO profile = homeDashboardAppService.getUserProfile();
        return R.ok(profile);
    }
}
