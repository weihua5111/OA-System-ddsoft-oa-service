package org.flowengine.admin.web.home.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.CheckinDTO;
import org.flowengine.admin.application.home.dto.CheckinRequest;
import org.flowengine.admin.application.home.dto.CheckinStatsDTO;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 考勤打卡REST API
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/checkin")
@Tag(name = "考勤打卡", description = "考勤打卡相关接口")
@SaCheckLogin
public class CheckinController {

    private final HomeDashboardAppService homeDashboardAppService;

    /**
     * 打卡
     */
    @PostMapping
    @Operation(summary = "打卡", description = "上下班打卡")
    public R<CheckinDTO> checkin(@RequestBody @Valid CheckinRequest request) {
        log.info("打卡: type={}", request.getCheckinType());
        CheckinDTO checkin = homeDashboardAppService.checkin(request);
        return R.ok("打卡成功", checkin);
    }

    /**
     * 获取今日打卡记录
     */
    @GetMapping("/today")
    @Operation(summary = "获取今日打卡记录", description = "获取当前用户今日的打卡记录")
    public R<CheckinDTO> getTodayCheckin() {
        log.info("获取今日打卡记录");
        CheckinDTO checkin = homeDashboardAppService.getTodayCheckin();
        return R.ok(checkin);
    }

    /**
     * 获取打卡统计
     */
    @GetMapping("/stats")
    @Operation(summary = "获取打卡统计", description = "获取当前用户的考勤统计信息")
    public R<CheckinStatsDTO> getCheckinStats() {
        log.info("获取打卡统计");
        CheckinStatsDTO stats = homeDashboardAppService.getCheckinStats();
        return R.ok(stats);
    }
}
