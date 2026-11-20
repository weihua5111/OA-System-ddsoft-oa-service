package org.flowengine.admin.web.meeting;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.meeting.dto.*;
import org.flowengine.admin.application.meeting.service.IMeetingMinutesService;
import org.flowengine.admin.application.meeting.service.IMeetingService;
import org.flowengine.admin.application.meeting.vo.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 会议管理控制器
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feOaMeetingController")
@RequiredArgsConstructor
@RequestMapping("/fe/oameeting/meeting")
@Tag(name = "会议管理", description = "会议管理相关接口")
public class OaMeetingController {

    private final IMeetingService meetingService;
    private final IMeetingMinutesService minutesService;

    // ==================== 会议管理接口 ====================

    @Operation(summary = "获取会议列表", description = "分页查询会议列表")
    @SaCheckLogin
    @PostMapping("/findMeetingBy")
    public R<IPage<MeetingVO>> findMeetingBy(@RequestBody MeetingQueryDTO dto) {
        return R.ok(meetingService.listPage(dto));
    }

    @Operation(summary = "获取会议详情", description = "根据ID获取会议详情")
    @SaCheckLogin
    @PostMapping("/MeetingDetails")
    public R<MeetingDetailVO> getMeetingDetails(@RequestBody MeetingIdDTO dto) {
        return R.ok(meetingService.getDetail(dto.getId()));
    }

    @Operation(summary = "保存会议", description = "创建或更新会议")
    @SaCheckLogin
    @PostMapping("/addMeeting")
    public R<String> addMeeting(@Valid @RequestBody MeetingSaveDTO dto) {
        return R.ok("保存成功", meetingService.saveMeeting(dto));
    }

    @Operation(summary = "删除会议", description = "根据ID删除会议")
    @SaCheckLogin
    @PostMapping("/delMeeting")
    public R<Boolean> delMeeting(@RequestBody MeetingIdDTO dto) {
        return R.ok(meetingService.deleteMeeting(dto.getId()));
    }

    @Operation(summary = "取消会议", description = "将会议状态置为已取消（不物理删除）")
    @SaCheckLogin
    @PostMapping("/cancelMeeting")
    public R<Boolean> cancelMeeting(@RequestBody MeetingIdDTO dto) {
        return R.ok(meetingService.cancelMeeting(dto.getId()));
    }

    @Operation(summary = "获取会议统计", description = "获取各状态会议数量统计")
    @SaCheckLogin
    @PostMapping("/findMeetingCount")
    public R<List<MeetingStatisticsVO.StatusCount>> findMeetingCount() {
        return R.ok(meetingService.getStatistics());
    }

    // ==================== 会议参与人接口 ====================

    @Operation(summary = "获取会议参与人", description = "获取会议的参与人列表")
    @SaCheckLogin
    @PostMapping("/findMeetingPerson")
    public R<List<MeetingPersonVO>> findMeetingPerson(@RequestBody MeetingIdDTO dto) {
        return R.ok(meetingService.getMeetingPersonList(dto.getMeetingId()));
    }

    @Operation(summary = "会议签到", description = "当前用户进行会议签到")
    @SaCheckLogin
    @PostMapping("/onMeetingSignIn")
    public R<Boolean> onMeetingSignIn(@RequestBody MeetingIdDTO dto) {
        return R.ok(meetingService.signIn(dto.getMeetingId()));
    }

    @Operation(summary = "会议报名", description = "当前用户进行会议报名")
    @SaCheckLogin
    @PostMapping("/meetingSignup")
    public R<Boolean> meetingSignup(@RequestBody MeetingSignupDTO dto) {
        return R.ok(meetingService.signup(dto));
    }

    // ==================== 会议部门接口 ====================

    @Operation(summary = "获取会议参与部门", description = "获取会议的参与部门列表")
    @SaCheckLogin
    @PostMapping("/findMeetingDept")
    public R<List<MeetingDeptVO>> findMeetingDept(@RequestBody MeetingIdDTO dto) {
        return R.ok(meetingService.getMeetingDeptList(dto.getMeetingId()));
    }

    @Operation(summary = "获取会议部门人员", description = "获取会议部门下的人员列表")
    @SaCheckLogin
    @PostMapping("/findMeetingDeptPerson")
    public R<List<MeetingDeptPersonVO>> findMeetingDeptPerson(@RequestBody MeetingIdDTO dto) {
        return R.ok(meetingService.getMeetingDeptPersonList(dto.getMeetingId()));
    }

    // ==================== 会议议程接口 ====================

    @Operation(summary = "获取会议议程", description = "获取会议的议程列表")
    @SaCheckLogin
    @PostMapping("/findMeetingAgenda")
    public R<List<MeetingAgendaVO>> findMeetingAgenda(@RequestBody MeetingIdDTO dto) {
        return R.ok(meetingService.getMeetingAgendaList(dto.getMeetingId()));
    }

    @Operation(summary = "删除会议议程", description = "根据ID删除会议议程")
    @SaCheckLogin
    @PostMapping("/delMeetingAgenda")
    public R<Boolean> delMeetingAgenda(@RequestBody AgendaIdDTO dto) {
        return R.ok(meetingService.deleteAgenda(dto.getId()));
    }

    // ==================== 催办接口 ====================

    @Operation(summary = "催办部门", description = "向会议参与部门发送催办通知")
    @SaCheckLogin
    @PostMapping("/callDept")
    public R<Boolean> callDept(@RequestBody MeetingRemindDTO dto) {
        return R.ok(meetingService.remindDept(dto));
    }

    @Operation(summary = "催办人员", description = "向会议参与人员发送催办通知")
    @SaCheckLogin
    @PostMapping("/callPerson")
    public R<Boolean> callPerson(@RequestBody MeetingRemindDTO dto) {
        return R.ok(meetingService.remindPerson(dto));
    }

    // ==================== 会议纪要接口 ====================

    @Operation(summary = "获取会议纪要", description = "获取会议的纪要列表")
    @SaCheckLogin
    @PostMapping("/findMeetingMinutes")
    public R<List<MeetingMinutesVO>> findMeetingMinutes(@RequestBody MeetingIdDTO dto) {
        return R.ok(minutesService.getMeetingMinutesList(dto.getMeetingId()));
    }

    @Operation(summary = "保存会议纪要", description = "创建或更新会议纪要")
    @SaCheckLogin
    @PostMapping("/addMeetingMinutes")
    public R<String> addMeetingMinutes(@Valid @RequestBody MinutesSaveDTO dto) {
        return R.ok("保存成功", minutesService.saveMinutes(dto));
    }

    // ==================== 会议分享接口 ====================

    @Operation(summary = "分享会议", description = "将会议分享给指定用户")
    @SaCheckLogin
    @PostMapping("/shareMeeting")
    public R<Boolean> shareMeeting(@RequestBody MeetingShareDTO dto) {
        return R.ok(meetingService.shareMeeting(dto));
    }

    // ==================== 单位报名接口 ====================

    @Operation(summary = "单位报名", description = "单位组织报名参加会议")
    @SaCheckLogin
    @PostMapping("/deptSignup")
    public R<Boolean> deptSignup(@RequestBody DeptSignupDTO dto) {
        return R.ok(meetingService.deptSignup(dto));
    }

    @Operation(summary = "个人报名", description = "个人报名参加会议")
    @SaCheckLogin
    @PostMapping("/singleSignup")
    public R<Boolean> singleSignup(@RequestBody MeetingSignupDTO dto) {
        return R.ok(meetingService.signup(dto));
    }

    // ==================== 日志接口 ====================

    @Operation(summary = "获取会议日志", description = "获取会议的操作日志")
    @SaCheckLogin
    @PostMapping("/Loglist")
    public R<IPage<MeetingLogVO>> getLoglist(@RequestBody MeetingLogQueryDTO dto) {
        return R.ok(meetingService.getMeetingLogList(dto));
    }

    // ==================== 内部DTO ====================

    @lombok.Data
    public static class MeetingIdDTO {
        private String id;
        private String meetingId;
    }

    @lombok.Data
    public static class AgendaIdDTO {
        private String id;
    }
}
