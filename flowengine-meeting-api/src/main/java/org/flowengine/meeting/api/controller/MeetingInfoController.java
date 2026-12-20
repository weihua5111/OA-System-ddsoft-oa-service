package org.flowengine.meeting.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.meeting.application.service.StatisticsAppService;
import org.flowengine.meeting.application.vo.InfoVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 就绪探测接口。前端 backendReady 开关据此判定后台是否已接入，必须轻量无 DB 查询。
 */
@SaCheckLogin
@RestController("meetingInfoController")
@RequestMapping("/api/meeting")
@RequiredArgsConstructor
public class MeetingInfoController {

    private final StatisticsAppService statisticsAppService;

    @GetMapping("/info")
    public R<InfoVO> info() {
        return R.ok(statisticsAppService.info());
    }
}
