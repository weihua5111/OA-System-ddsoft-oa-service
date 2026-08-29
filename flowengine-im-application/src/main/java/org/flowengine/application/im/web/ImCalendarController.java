package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.application.im.service.ImCalendarService;
import org.flowengine.im.domain.model.entity.ImCalendar;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * IM日历控制器
 * 迁移自: jeespring iim/MyCalendarController
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/im/calendar")
@RequiredArgsConstructor
@Tag(name = "IM日历", description = "IM日历管理接口")
public class ImCalendarController {

    private final ImCalendarService calendarService;

    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "查询日历列表", description = "根据用户ID查询日历事件列表，不传则查全部")
    public R<List<ImCalendar>> list(
            @Parameter(description = "用户ID") @RequestParam(required = false) Long userId) {
        List<ImCalendar> result;
        if (userId != null) {
            result = calendarService.listByUserId(userId);
        } else {
            result = calendarService.listAll();
        }
        return R.ok(result);
    }

    @SaCheckLogin
    @GetMapping("/{id}")
    @Operation(summary = "查询日历详情", description = "根据ID查询日历事件详情")
    public R<ImCalendar> getById(
            @Parameter(description = "日历ID") @PathVariable Long id) {
        return R.ok(calendarService.getById(id));
    }

    @SaCheckLogin
    @PostMapping
    @Operation(summary = "新建日历事件", description = "创建新的日历事件")
    public R<Void> save(@Valid @RequestBody ImCalendar calendar) {
        calendarService.save(calendar);
        return R.ok();
    }

    @SaCheckLogin
    @PutMapping
    @Operation(summary = "更新日历事件", description = "更新已有的日历事件")
    public R<Void> update(@Valid @RequestBody ImCalendar calendar) {
        calendarService.save(calendar);
        return R.ok();
    }

    @SaCheckLogin
    @DeleteMapping("/{id}")
    @Operation(summary = "删除日历事件", description = "根据ID删除日历事件")
    public R<Void> delete(
            @Parameter(description = "日历ID") @PathVariable Long id) {
        calendarService.deleteById(id);
        return R.ok();
    }

    @SaCheckLogin
    @PutMapping("/resize")
    @Operation(summary = "缩放日历事件", description = "通过调整开始/结束时间缩放日历事件")
    public R<Void> resize(
            @Parameter(description = "日历ID") @RequestParam Long id,
            @Parameter(description = "开始时间") @RequestParam String startTime,
            @Parameter(description = "结束时间") @RequestParam String endTime) {
        calendarService.resize(id, startTime, endTime);
        return R.ok();
    }

    @SaCheckLogin
    @PutMapping("/drag")
    @Operation(summary = "拖拽日历事件", description = "拖拽日历事件到新的时间位置，同时调整开始和结束时间")
    public R<Void> drag(
            @Parameter(description = "日历ID") @RequestParam Long id,
            @Parameter(description = "开始时间") @RequestParam String startTime,
            @Parameter(description = "结束时间") @RequestParam String endTime) {
        calendarService.drag(id, startTime, endTime);
        return R.ok();
    }
}
