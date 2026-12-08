package org.flowengine.admin.web.oa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.CalendarEventQueryDTO;
import org.flowengine.admin.application.oa.project.dto.CalendarEventSaveRequest;
import org.flowengine.admin.application.oa.project.dto.CalendarEventVO;
import org.flowengine.admin.application.oa.project.dto.CalendarReplySaveRequest;
import org.flowengine.admin.application.oa.project.dto.CalendarReplyVO;
import org.flowengine.admin.application.oa.project.service.OaCalendarAppService;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 个人日历 REST API
 *
 * 依赖：OaCalendarAppService
 * 被依赖：PC 端 views/_business/rili-calendar、移动端 appfa pages/calendar
 * 约束：控制器只做「取登录用户 → 转发 → 包 R」，校验与业务规则都在应用服务。
 */
@Slf4j
@RestController("feOaCalendarController")
@RequiredArgsConstructor
@RequestMapping("/fe/oa/calendar")
@Tag(name = "个人日历", description = "日历日程增删改查")
@SaCheckLogin
public class OaCalendarController {

    private final OaCalendarAppService calendarAppService;

    @GetMapping("/events")
    @Operation(summary = "查询日历事件", description = "按时间窗口返回当前用户的日程；重复事件在窗口内展开")
    public R<List<CalendarEventVO>> listEvents(@ModelAttribute CalendarEventQueryDTO query) {
        Long userId = LoginHelper.getUserId();
        log.info("查询日历事件: userId={}, range=[{}, {}]", userId, query.getStartTime(), query.getEndTime());
        return R.ok(calendarAppService.listEvents(userId, query));
    }

    @GetMapping("/events/{id}")
    @Operation(summary = "查询日历事件详情")
    public R<CalendarEventVO> getEvent(
            @Parameter(description = "事件ID") @PathVariable String id) {
        return R.ok(calendarAppService.getEvent(LoginHelper.getUserId(), id));
    }

    @PostMapping("/events")
    @Operation(summary = "新建日历事件")
    public R<CalendarEventVO> createEvent(@RequestBody CalendarEventSaveRequest request) {
        return R.ok("创建成功", calendarAppService.createEvent(LoginHelper.getUserId(), request));
    }

    @PutMapping("/events/{id}")
    @Operation(summary = "编辑日历事件", description = "重复事件修改整个序列")
    public R<CalendarEventVO> updateEvent(
            @Parameter(description = "事件ID") @PathVariable String id,
            @RequestBody CalendarEventSaveRequest request) {
        return R.ok("保存成功", calendarAppService.updateEvent(LoginHelper.getUserId(), id, request));
    }

    @DeleteMapping("/events/{id}")
    @Operation(summary = "删除日历事件", description = "重复事件删除整个序列")
    public R<Void> deleteEvent(
            @Parameter(description = "事件ID") @PathVariable String id) {
        calendarAppService.deleteEvent(LoginHelper.getUserId(), id);
        return R.ok("删除成功");
    }

    @GetMapping("/events/{id}/replies")
    @Operation(summary = "查询工作情况回复", description = "日程详情页时间轴；所有者与协同人可读，按时间正序")
    public R<List<CalendarReplyVO>> listReplies(
            @Parameter(description = "事件ID") @PathVariable String id) {
        return R.ok(calendarAppService.listReplies(LoginHelper.getUserId(), id));
    }

    @PostMapping("/events/{id}/replies")
    @Operation(summary = "新增工作情况回复",
        description = "内容+状态+附件+@人员；被@人员自动成为协同人（等同时分享），仅所有者与协同人可回复")
    public R<CalendarReplyVO> addReply(
            @Parameter(description = "事件ID") @PathVariable String id,
            @RequestBody CalendarReplySaveRequest request) {
        return R.ok("回复成功", calendarAppService.addReply(LoginHelper.getUserId(), id, request));
    }
}
