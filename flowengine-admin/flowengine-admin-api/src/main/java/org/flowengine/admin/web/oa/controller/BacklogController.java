package org.flowengine.admin.web.oa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.BacklogStatsDTO;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 待办统计REST API
 * 提供首页面板的待办统计数据
 *
 */
@Slf4j
@RestController("feBacklogController")
@RequiredArgsConstructor
@RequestMapping("/fe/backlog")
@Tag(name = "待办统计", description = "待办统计数据接口")
@SaCheckLogin
public class BacklogController {

    private final HomeDashboardAppService dashboardAppService;

    /**
     * 获取待办统计数据
     * 对应 BacklogPanel 组件
     *
     * @return 待办统计数据
     */
    @GetMapping("/stats")
    @Operation(summary = "获取待办统计数据", description = "获取首页面板待办统计数据，包含待办数量、已办数量、待阅数量")
    public R<BacklogStatsDTO> getBacklogStats() {
        log.info("获取待办统计数据");
        BacklogStatsDTO stats = dashboardAppService.getBacklogStats();
        return R.ok(stats);
    }
}
