package org.flowengine.admin.web.oa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.NavDTO;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 导航REST API
 * 提供平台导航列表
 *
 */
@Slf4j
@RestController("feNavController")
@RequiredArgsConstructor
@RequestMapping("/fe/nav")
@Tag(name = "导航", description = "平台导航接口")
@SaCheckLogin
public class NavController {

    private final HomeDashboardAppService dashboardAppService;

    /**
     * 获取平台导航列表
     * 对应 AffairsPlatformNavPanel 组件
     *
     * @param type 导航类型: main(主导航)/side(侧边栏)/quick(快捷导航)
     * @return 导航列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取平台导航", description = "获取平台导航列表，支持按类型筛选")
    public R<List<NavDTO>> getNavList(
            @Parameter(description = "导航类型: main/side/quick") @RequestParam(required = false) String type) {
        log.info("获取平台导航: type={}", type);
        List<NavDTO> navs = dashboardAppService.getNavList(type);
        return R.ok(navs);
    }
}
