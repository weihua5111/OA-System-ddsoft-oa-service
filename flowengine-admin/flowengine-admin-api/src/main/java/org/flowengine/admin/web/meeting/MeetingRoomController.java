package org.flowengine.admin.web.meeting;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.meeting.dto.MeetingRoomQueryDTO;
import org.flowengine.admin.application.meeting.dto.MeetingRoomSaveDTO;
import org.flowengine.admin.application.meeting.service.IMeetingRoomService;
import org.flowengine.admin.application.meeting.vo.MeetingRoomVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 会议室管理控制器
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feMeetingRoomController")
@RequiredArgsConstructor
@RequestMapping("/fe/oameeting/room")
@Tag(name = "会议室管理", description = "会议室管理相关接口")
public class MeetingRoomController {

    private final IMeetingRoomService meetingRoomService;

    @Operation(summary = "获取会议室列表", description = "分页查询会议室列表")
    @SaCheckLogin
    @PostMapping("/getMeetingRoomList")
    public R<IPage<MeetingRoomVO>> getMeetingRoomList(@RequestBody MeetingRoomQueryDTO dto) {
        return R.ok(meetingRoomService.listPage(dto));
    }

    @Operation(summary = "获取会议室下拉列表", description = "获取启用的会议室下拉列表")
    @SaCheckLogin
    @PostMapping("/getRoomList")
    public R<List<MeetingRoomVO>> getRoomList() {
        return R.ok(meetingRoomService.getSelectList());
    }

    @Operation(summary = "保存会议室", description = "创建或更新会议室")
    @SaCheckPermission("oa:meeting:roomAdd")
    @PostMapping("/addMeetingRoom")
    public R<String> addMeetingRoom(@Valid @RequestBody MeetingRoomSaveDTO dto) {
        return R.ok("保存成功", meetingRoomService.saveMeetingRoom(dto));
    }

    @Operation(summary = "删除会议室", description = "根据ID删除会议室")
    @SaCheckPermission("oa:meeting:roomRemove")
    @PostMapping("/delMeetingRoom")
    public R<Boolean> delMeetingRoom(@RequestBody MeetingRoomIdDTO dto) {
        return R.ok(meetingRoomService.deleteMeetingRoom(dto.getId()));
    }

    @Operation(summary = "获取会议室详情", description = "根据ID获取会议室详情")
    @SaCheckLogin
    @PostMapping("/getMeetingRoomDetail")
    public R<MeetingRoomVO> getMeetingRoomDetail(@RequestBody MeetingRoomIdDTO dto) {
        return R.ok(meetingRoomService.getDetail(dto.getId()));
    }

    @Operation(summary = "获取会议室使用情况", description = "获取会议室的使用记录列表")
    @SaCheckLogin
    @PostMapping("/getMeetingRoomUsageList")
    public R<List<MeetingRoomVO>> getMeetingRoomUsageList(@RequestBody MeetingRoomIdDTO dto) {
        return R.ok(meetingRoomService.getRoomUsageList(dto.getId()));
    }

    @lombok.Data
    public static class MeetingRoomIdDTO {
        private String id;
    }
}
