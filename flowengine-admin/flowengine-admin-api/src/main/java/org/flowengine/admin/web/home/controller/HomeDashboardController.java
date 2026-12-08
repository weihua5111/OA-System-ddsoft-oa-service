package org.flowengine.admin.web.home.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.*;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 首页面板综合REST API
 * 整合用户信息、快捷应用、流程、消息、新闻公告、日历日程、会议、通讯录、考勤、任务等模块
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/home")
@Tag(name = "首页面板综合API", description = "首页面板各模块综合接口")
@Validated
@SaCheckLogin
public class HomeDashboardController {

    private final HomeDashboardAppService homeDashboardAppService;

    // ==================== 用户信息模块 ====================

    /**
     * 获取当前用户信息
     */
    @GetMapping("/user/info")
    @Operation(summary = "获取当前用户信息", description = "获取当前登录用户的基本信息")
    public R<UserInfoDTO> getUserInfo() {
        log.info("获取当前用户信息");
        UserInfoDTO userInfo = homeDashboardAppService.getUserInfo();
        return R.ok(userInfo);
    }

    /**
     * 获取用户详细资料
     */
    @GetMapping("/user/profile")
    @Operation(summary = "获取用户详细资料", description = "获取当前登录用户的详细资料")
    public R<UserProfileDTO> getUserProfile() {
        log.info("获取用户详细资料");
        UserProfileDTO profile = homeDashboardAppService.getUserProfile();
        return R.ok(profile);
    }

    // ==================== 快捷应用模块 ====================

    /**
     * 获取快捷应用列表
     */
    @GetMapping("/app/quick/list")
    @Operation(summary = "获取快捷应用列表", description = "获取当前用户的快捷应用列表")
    public R<List<QuickAppDTO>> getQuickAppList() {
        log.info("获取快捷应用列表");
        List<QuickAppDTO> apps = homeDashboardAppService.getQuickAppList();
        return R.ok(apps);
    }

    /**
     * 保存快捷应用配置
     */
    @PostMapping("/app/quick/save")
    @Operation(summary = "保存快捷应用配置", description = "保存用户选择的快捷应用配置")
    public R<Void> saveQuickAppConfig(@RequestBody @Valid SaveQuickAppRequest request) {
        log.info("保存快捷应用配置: appIds={}", request.getAppIds());
        boolean success = homeDashboardAppService.saveQuickAppConfig(request);
        return success ? R.ok("success") : R.fail("保存失败");
    }

    // ==================== 流程模块 ====================

    /**
     * 获取可启动流程列表
     */
    @GetMapping("/flow/definition/list")
    @Operation(summary = "获取可启动流程列表", description = "获取当前用户有权启动的流程定义列表")
    public R<List<FlowDefinitionDTO>> getFlowDefinitionList() {
        log.info("获取可启动流程列表");
        List<FlowDefinitionDTO> definitions = homeDashboardAppService.getFlowDefinitionList();
        return R.ok(definitions);
    }

    /**
     * 启动流程
     */
    @PostMapping("/flow/start")
    @Operation(summary = "启动流程", description = "启动一个新的流程实例")
    public R<String> startFlow(@RequestBody @Valid FlowStartRequest request) {
        log.info("启动流程: processKey={}", request.getProcessDefinitionKey());
        String processInstanceId = homeDashboardAppService.startFlow(request);
        return R.ok("流程启动成功", processInstanceId);
    }

    /**
     * 获取流程统计数据
     */
    @GetMapping("/flow/report")
    @Operation(summary = "获取流程统计数据", description = "获取当前用户的流程统计数据")
    public R<FlowReportDTO> getFlowReport() {
        log.info("获取流程统计数据");
        FlowReportDTO report = homeDashboardAppService.getFlowReport();
        return R.ok(report);
    }

    // ==================== 消息模块 ====================

    /**
     * 获取消息列表
     */
    @GetMapping("/message/list")
    @Operation(summary = "获取消息列表", description = "获取当前用户的消息列表")
    public R<List<MessageDTO>> getMessageList() {
        log.info("获取消息列表");
        List<MessageDTO> messages = homeDashboardAppService.getMessageList();
        return R.ok(messages);
    }

    /**
     * 获取未读消息数量
     */
    @GetMapping("/message/unread/count")
    @Operation(summary = "获取未读消息数量", description = "获取当前用户各类未读消息数量")
    public R<UnreadCountDTO> getUnreadCount() {
        log.info("获取未读消息数量");
        UnreadCountDTO count = homeDashboardAppService.getUnreadCount();
        return R.ok(count);
    }

    /**
     * 标记消息已读
     */
    @PutMapping("/message/read/{id}")
    @Operation(summary = "标记消息已读", description = "将指定消息标记为已读状态")
    public R<Void> markMessageRead(
            @Parameter(description = "消息ID") @PathVariable Long id) {
        log.info("标记消息已读: messageId={}", id);
        boolean success = homeDashboardAppService.markMessageRead(id);
        return success ? R.ok("success") : R.fail("标记失败");
    }

    // ==================== 新闻公告模块 ====================

    /**
     * 获取新闻列表
     */
    @GetMapping("/news/list")
    @Operation(summary = "获取新闻列表", description = "获取新闻列表")
    public R<List<NewsDTO>> getNewsList() {
        log.info("获取新闻列表");
        List<NewsDTO> news = homeDashboardAppService.getNewsList();
        return R.ok(news);
    }

    /**
     * 获取新闻详情
     */
    @GetMapping("/news/detail/{id}")
    @Operation(summary = "获取新闻详情", description = "根据ID获取新闻详情")
    public R<NewsDTO> getNewsDetail(
            @Parameter(description = "新闻ID") @PathVariable Long id) {
        log.info("获取新闻详情: newsId={}", id);
        NewsDTO news = homeDashboardAppService.getNewsDetail(id);
        return R.ok(news);
    }

    /**
     * 获取公告列表
     */
    @GetMapping("/notice/list")
    @Operation(summary = "获取公告列表", description = "获取公告列表")
    public R<List<NoticeDTO>> getNoticeList() {
        log.info("获取公告列表");
        List<NoticeDTO> notices = homeDashboardAppService.getNoticeList();
        return R.ok(notices);
    }

    // ==================== 日历日程模块 ====================

    /**
     * 获取日程事件列表
     */
    @GetMapping("/calendar/events")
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
    @PostMapping("/calendar/event")
    @Operation(summary = "创建日程", description = "创建新的日程事件")
    public R<CalendarEventDTO> createCalendarEvent(@RequestBody @Valid SaveCalendarEventRequest request) {
        log.info("创建日程: title={}", request.getTitle());
        CalendarEventDTO event = homeDashboardAppService.createCalendarEvent(request);
        return R.ok("创建成功", event);
    }

    /**
     * 删除日程
     */
    @DeleteMapping("/calendar/event/{id}")
    @Operation(summary = "删除日程", description = "删除指定的日程事件")
    public R<Void> deleteCalendarEvent(
            @Parameter(description = "事件ID") @PathVariable String id) {
        log.info("删除日程: eventId={}", id);
        boolean success = homeDashboardAppService.deleteCalendarEvent(id);
        return success ? R.ok("success") : R.fail("删除失败");
    }

    // ==================== 会议模块 ====================

    /**
     * 获取会议列表
     */
    @GetMapping("/meeting/list")
    @Operation(summary = "获取会议列表", description = "获取当前用户的会议列表")
    public R<List<MeetingDTO>> getMeetingList() {
        log.info("获取会议列表");
        List<MeetingDTO> meetings = homeDashboardAppService.getMeetingList();
        return R.ok(meetings);
    }

    /**
     * 创建会议
     */
    @PostMapping("/meeting")
    @Operation(summary = "创建会议", description = "创建新的会议")
    public R<MeetingDTO> createMeeting(@RequestBody @Valid MeetingCreateRequest request) {
        log.info("创建会议: title={}", request.getTitle());
        MeetingDTO meeting = homeDashboardAppService.createMeeting(request);
        return R.ok("创建成功", meeting);
    }

    // ==================== 通讯录模块 ====================

    /**
     * 获取通讯录列表
     */
    @GetMapping("/contact/list")
    @Operation(summary = "获取通讯录列表", description = "获取通讯录联系人列表")
    public R<List<ContactDTO>> getContactList() {
        log.info("获取通讯录列表");
        List<ContactDTO> contacts = homeDashboardAppService.getContactList();
        return R.ok(contacts);
    }

    /**
     * 搜索通讯录
     */
    @GetMapping("/contact/search")
    @Operation(summary = "搜索通讯录", description = "根据关键字搜索通讯录")
    public R<List<ContactDTO>> searchContact(ContactSearchDTO searchDTO) {
        log.info("搜索通讯录: keyword={}", searchDTO.getKeyword());
        List<ContactDTO> contacts = homeDashboardAppService.searchContact(searchDTO);
        return R.ok(contacts);
    }

    // ==================== 考勤打卡模块 ====================

    /**
     * 打卡
     */
    @PostMapping("/checkin")
    @Operation(summary = "打卡", description = "上下班打卡")
    public R<CheckinDTO> checkin(@RequestBody @Valid CheckinRequest request) {
        log.info("打卡: type={}", request.getCheckinType());
        CheckinDTO checkin = homeDashboardAppService.checkin(request);
        return R.ok("打卡成功", checkin);
    }

    /**
     * 获取今日打卡记录
     */
    @GetMapping("/checkin/today")
    @Operation(summary = "获取今日打卡记录", description = "获取当前用户今日的打卡记录")
    public R<CheckinDTO> getTodayCheckin() {
        log.info("获取今日打卡记录");
        CheckinDTO checkin = homeDashboardAppService.getTodayCheckin();
        return R.ok(checkin);
    }

    /**
     * 获取打卡统计
     */
    @GetMapping("/checkin/stats")
    @Operation(summary = "获取打卡统计", description = "获取当前用户的考勤统计信息")
    public R<CheckinStatsDTO> getCheckinStats() {
        log.info("获取打卡统计");
        CheckinStatsDTO stats = homeDashboardAppService.getCheckinStats();
        return R.ok(stats);
    }

    // ==================== 任务模块 ====================

    /**
     * 获取任务列表
     */
    @GetMapping("/task/list")
    @Operation(summary = "获取任务列表", description = "获取当前用户的任务列表")
    public R<List<TaskDTO>> getTaskList() {
        log.info("获取任务列表");
        List<TaskDTO> tasks = homeDashboardAppService.getTaskList();
        return R.ok(tasks);
    }

    /**
     * 获取任务详情
     */
    @GetMapping("/task/detail/{id}")
    @Operation(summary = "获取任务详情", description = "根据ID获取任务详情")
    public R<TaskDetailDTO> getTaskDetail(
            @Parameter(description = "任务ID") @PathVariable String id) {
        log.info("获取任务详情: taskId={}", id);
        TaskDetailDTO detail = homeDashboardAppService.getTaskDetail(id);
        return R.ok(detail);
    }

    /**
     * 创建任务
     */
    @PostMapping("/task")
    @Operation(summary = "创建任务", description = "创建新任务")
    public R<String> createTask(@RequestBody @Valid TaskCreateRequest request) {
        log.info("创建任务: title={}", request.getTitle());
        String taskId = homeDashboardAppService.createTask(request);
        return R.ok("创建成功", taskId);
    }
}
