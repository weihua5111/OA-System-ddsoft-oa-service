package org.flowengine.admin.web.oa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.DutyDTO;
import org.flowengine.admin.application.home.dto.DutyStatsDTO;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 值班管理REST API
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/duty")
@Tag(name = "值班管理", description = "值班管理相关接口")
@SaCheckLogin
public class DutyController {

    private final HomeDashboardAppService homeDashboardAppService;

    /**
     * 获取值班表
     *
     * @param month 月份，格式: yyyy-MM
     */
    @GetMapping("/list")
    @Operation(summary = "获取值班表", description = "按月份获取值班表")
    public R<List<DutyDTO>> getDutyList(
            @Parameter(description = "月份，格式: yyyy-MM") @RequestParam String month) {
        log.info("获取值班表: month={}", month);
        List<DutyDTO> duties = homeDashboardAppService.getDutyList(month);
        return R.ok(duties);
    }

    /**
     * 获取值班统计
     */
    @GetMapping("/stats")
    @Operation(summary = "获取值班统计", description = "获取白班、夜班次数统计及我的值班次数")
    public R<DutyStatsDTO> getDutyStats() {
        log.info("获取值班统计");
        DutyStatsDTO stats = homeDashboardAppService.getDutyStats();
        return R.ok(stats);
    }
}
