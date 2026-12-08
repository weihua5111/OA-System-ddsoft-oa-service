package org.flowengine.admin.web.home.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.CalendarEventDTO;
import org.flowengine.admin.application.home.dto.SaveCalendarEventRequest;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 日历日程REST API
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/calendar")
@Tag(name = "日历日程", description = "日历日程相关接口")
@SaCheckLogin
public class CalendarController {

    private final HomeDashboardAppService homeDashboardAppService;

    /**
     * 获取日程事件列表
     */
    @GetMapping("/events")
    @Operation(summary = "获取日程事件列表", description = "获取指定年月的日程事件列表")
    public R<List<CalendarEventDTO>> getCalendarEvents(
            @Parameter(description = "年份") @RequestParam Integer year,
            @Parameter(description = "月份") @RequestParam Integer month) {
        log.info("获取日程事件列表: year={}, month={}", year, month);
        List<CalendarEventDTO> events = homeDashboardAppService.getCalendarEvents(year, month);
        return R.ok(events);
    }

    /**
     * 创建日程
     */
    @PostMapping("/event")
    @Operation(summary = "创建日程", description = "创建新的日程事件")
    public R<CalendarEventDTO> createCalendarEvent(@RequestBody @Valid SaveCalendarEventRequest request) {
        log.info("创建日程: title={}", request.getTitle());
        CalendarEventDTO event = homeDashboardAppService.createCalendarEvent(request);
        return R.ok("创建成功", event);
    }

    /**
     * 删除日程
     */
    @DeleteMapping("/event/{id}")
    @Operation(summary = "删除日程", description = "删除指定的日程事件")
    public R<Void> deleteCalendarEvent(
            @Parameter(description = "事件ID") @PathVariable String id) {
        log.info("删除日程: eventId={}", id);
        boolean success = homeDashboardAppService.deleteCalendarEvent(id);
        return success ? R.ok("success") : R.fail("删除失败");
    }
}
