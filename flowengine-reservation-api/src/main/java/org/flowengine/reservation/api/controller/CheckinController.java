package org.flowengine.reservation.api.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.application.cmd.CheckinCmd;
import org.flowengine.reservation.application.service.QueueApplicationService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 签到接口。
 * 手册 §1.4 冻结 {@code POST /reservation/checkin}，权限「登录即可」。
 *
 * <p>单开一个控制器而不是并入 QueueController，是因为签到的触发者是申请人自己
 * （扫码、定位、人工代签），而叫号是窗口人员操作，两者的权限与使用场景完全不同。
 */
@Slf4j
@RestController("reservationCheckinController")
@RequestMapping("/reservation/checkin")
@RequiredArgsConstructor
@SaCheckLogin
public class CheckinController {

    private final QueueApplicationService queueService;

    /**
     * 签到。
     *
     * @param cmd 签到入参
     */
    @PostMapping
    public R<Void> checkin(@RequestBody CheckinCmd cmd) {
        queueService.checkin(cmd);
        return R.ok();
    }
}
