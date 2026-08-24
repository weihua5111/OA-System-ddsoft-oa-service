package org.flowengine.admin.web.oa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.*;
import org.flowengine.admin.application.oa.project.service.OaCalendarAppService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * OA日历REST API
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController("feOaCalendarController")
@RequiredArgsConstructor
@RequestMapping("/fe/oa/calendar")
@Tag(name = "OA日历", description = "日历相关接口")
public class OaCalendarController {

    private final OaCalendarAppService calendarAppService;

    @GetMapping("/events")
    @Operation(summary = "获取日历事件列表")
    public R<List<CalendarEventDTO>> getEvents(
            @Parameter(description = "年份") @RequestParam Integer year,
            @Parameter(description = "月份") @RequestParam Integer month,
            @Parameter(description = "项目ID") @RequestParam(required = false) String projectId) {
        log.info("获取日历事件列表: year={}, month={}, projectId={}", year, month, projectId);
        List<CalendarEventDTO> events = calendarAppService.getEvents(year, month, projectId);
        return R.ok(events);
    }
}
