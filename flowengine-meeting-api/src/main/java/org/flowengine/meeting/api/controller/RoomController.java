package org.flowengine.meeting.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.meeting.application.dto.RoomImageDTO;
import org.flowengine.meeting.application.dto.RoomImageRemoveDTO;
import org.flowengine.meeting.application.dto.RoomSaveDTO;
import org.flowengine.meeting.application.dto.RoomStatusDTO;
import org.flowengine.meeting.application.service.RoomAppService;
import org.flowengine.meeting.application.vo.ReservationVO;
import org.flowengine.meeting.application.vo.RoomVO;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * 会议室接口：列表/详情/增删改/图库/状态/占用日历。
 */
@SaCheckLogin
@RestController("meetingRoomController")
@RequestMapping("/api/meeting/room")
@RequiredArgsConstructor
public class RoomController {

    private final RoomAppService roomAppService;

    @GetMapping("/list")
    public R<PageResult<RoomVO>> list(@RequestParam(defaultValue = "1") int pageNum,
                                      @RequestParam(defaultValue = "20") int pageSize,
                                      @RequestParam(required = false) String building,
                                      @RequestParam(required = false) String floor,
                                      @RequestParam(required = false) String status,
                                      @RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) Integer capacityMin) {
        var query = new org.flowengine.meeting.domain.model.meeting.query.RoomQuery(
                building, floor, status, keyword, capacityMin);
        return R.ok(roomAppService.list(pageNum, pageSize, query));
    }

    @GetMapping("/{id}")
    public R<RoomVO> detail(@PathVariable Long id) {
        return R.ok(roomAppService.detail(id));
    }

    @PostMapping("/save")
    public R<RoomVO> save(@RequestBody RoomSaveDTO dto) {
        return R.ok(roomAppService.save(dto));
    }

    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable Long id) {
        roomAppService.remove(id);
        return R.ok();
    }

    @PostMapping("/status/{id}")
    public R<RoomVO> changeStatus(@PathVariable Long id, @RequestBody RoomStatusDTO dto) {
        return R.ok(roomAppService.changeStatus(id, dto));
    }

    @PostMapping("/image")
    public R<RoomVO> addImage(@RequestBody RoomImageDTO dto) {
        return R.ok(roomAppService.addImage(dto));
    }

    @DeleteMapping("/image")
    public R<RoomVO> removeImage(@RequestBody RoomImageRemoveDTO dto) {
        return R.ok(roomAppService.removeImage(dto));
    }

    @GetMapping("/{id}/calendar")
    public R<List<ReservationVO>> calendar(@PathVariable Long id,
                                           @RequestParam(required = false) String date,
                                           @RequestParam(required = false) String startDate,
                                           @RequestParam(required = false) String endDate) {
        LocalDate from = startDate != null ? LocalDate.parse(startDate)
                : date != null ? LocalDate.parse(date) : LocalDate.now();
        LocalDate to = endDate != null ? LocalDate.parse(endDate) : from;
        return R.ok(roomAppService.calendar(id, from, to));
    }
}
