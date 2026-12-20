package org.flowengine.meeting.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.meeting.application.dto.ReservationCheckDTO;
import org.flowengine.meeting.application.dto.ReservationSaveDTO;
import org.flowengine.meeting.application.service.ReservationAppService;
import org.flowengine.meeting.application.vo.CheckVO;
import org.flowengine.meeting.application.vo.ReservationVO;
import org.springframework.web.bind.annotation.*;

/**
 * 会议室预定接口：冲突预检/保存/取消/我的预定/会议关联占用。
 */
@SaCheckLogin
@RestController("meetingReservationController")
@RequestMapping("/api/meeting/reservation")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationAppService reservationAppService;

    @PostMapping("/check")
    public R<CheckVO> check(@RequestBody ReservationCheckDTO dto) {
        return R.ok(reservationAppService.check(dto));
    }

    @PostMapping("/save")
    public R<ReservationVO> save(@RequestBody ReservationSaveDTO dto) {
        return R.ok(reservationAppService.save(dto));
    }

    @PostMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable Long id) {
        reservationAppService.cancel(id);
        return R.ok();
    }

    @GetMapping("/my")
    public R<PageResult<ReservationVO>> my(@RequestParam(defaultValue = "1") int pageNum,
                                           @RequestParam(defaultValue = "20") int pageSize,
                                           @RequestParam(required = false) String status) {
        return R.ok(reservationAppService.my(pageNum, pageSize, status));
    }

    @GetMapping("/of-meeting")
    public R<ReservationVO> ofMeeting(@RequestParam Long meetingId) {
        return R.ok(reservationAppService.ofMeeting(meetingId));
    }
}
