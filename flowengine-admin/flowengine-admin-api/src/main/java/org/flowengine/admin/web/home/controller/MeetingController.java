package org.flowengine.admin.web.home.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.MeetingCreateRequest;
import org.flowengine.admin.application.home.dto.MeetingDTO;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 会议REST API
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController("adminMeetingController")
@RequiredArgsConstructor
@RequestMapping("/fe/meeting")
@Tag(name = "会议管理", description = "会议相关接口")
public class MeetingController {

    private final HomeDashboardAppService homeDashboardAppService;

    /**
     * 获取会议列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取会议列表", description = "获取当前用户的会议列表")
    public R<List<MeetingDTO>> getMeetingList() {
        log.info("获取会议列表");
        List<MeetingDTO> meetings = homeDashboardAppService.getMeetingList();
        return R.ok(meetings);
    }

    /**
     * 创建会议
     */
    @PostMapping
    @Operation(summary = "创建会议", description = "创建新的会议")
    public R<MeetingDTO> createMeeting(@RequestBody @Valid MeetingCreateRequest request) {
        log.info("创建会议: title={}", request.getTitle());
        MeetingDTO meeting = homeDashboardAppService.createMeeting(request);
        return R.ok("创建成功", meeting);
    }
}
