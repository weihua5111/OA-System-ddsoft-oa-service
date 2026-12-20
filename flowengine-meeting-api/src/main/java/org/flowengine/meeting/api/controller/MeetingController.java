package org.flowengine.meeting.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.meeting.application.dto.MeetingSaveDTO;
import org.flowengine.meeting.application.service.MeetingAppService;
import org.flowengine.meeting.application.service.StatisticsAppService;
import org.flowengine.meeting.application.vo.MeetingDetailVO;
import org.flowengine.meeting.application.vo.MeetingLogVO;
import org.flowengine.meeting.application.vo.MeetingVO;
import org.flowengine.meeting.application.vo.StatisticsVO;
import org.flowengine.meeting.domain.model.meeting.query.MeetingQuery;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * 会议主流程接口：三视图列表/详情/生命周期流转/日志/统计。
 */
@SaCheckLogin
@RestController("meetingMainController")
@RequestMapping("/api/meeting")
@RequiredArgsConstructor
public class MeetingController {

    private final MeetingAppService meetingAppService;
    private final StatisticsAppService statisticsAppService;

    @PostMapping("/list")
    public R<PageResult<MeetingVO>> list(@RequestParam(defaultValue = "1") int pageNum,
                                         @RequestParam(defaultValue = "20") int pageSize,
                                         @RequestParam(required = false) String status,
                                         @RequestParam(required = false) String type,
                                         @RequestParam(required = false) String keyword,
                                         @RequestParam(required = false) String host,
                                         @RequestParam(required = false) String dateFrom,
                                         @RequestParam(required = false) String dateTo,
                                         @RequestParam(required = false) Boolean mine) {
        Long hostUserId = Boolean.TRUE.equals(mine) ? SecurityUtils.getUserId() : null;
        var query = new MeetingQuery(status, type, keyword, host,
                dateFrom == null ? null : LocalDate.parse(dateFrom),
                dateTo == null ? null : LocalDate.parse(dateTo), hostUserId);
        return R.ok(meetingAppService.list(pageNum, pageSize, query));
    }

    @GetMapping("/statistics")
    public R<StatisticsVO> statistics() {
        return R.ok(statisticsAppService.stats());
    }

    @GetMapping("/{id}")
    public R<MeetingDetailVO> detail(@PathVariable Long id) {
        return R.ok(meetingAppService.detail(id));
    }

    @PostMapping("/save")
    public R<MeetingVO> save(@RequestBody MeetingSaveDTO dto) {
        return R.ok(meetingAppService.save(dto));
    }

    @PostMapping("/{id}/publish")
    public R<Void> publish(@PathVariable Long id) {
        meetingAppService.publish(id);
        return R.ok();
    }

    @PostMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable Long id) {
        meetingAppService.cancel(id);
        return R.ok();
    }

    @PostMapping("/{id}/start")
    public R<Void> start(@PathVariable Long id) {
        meetingAppService.start(id);
        return R.ok();
    }

    @PostMapping("/{id}/finish")
    public R<Void> finish(@PathVariable Long id) {
        meetingAppService.finish(id);
        return R.ok();
    }

    @GetMapping("/{id}/log")
    public R<List<MeetingLogVO>> log(@PathVariable Long id) {
        return R.ok(meetingAppService.log(id));
    }
}
