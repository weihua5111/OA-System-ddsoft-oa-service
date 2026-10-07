package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.api.vo.QueueTicketVO;
import org.flowengine.reservation.api.vo.WaitingVO;
import org.flowengine.reservation.application.cmd.QueueCallCmd;
import org.flowengine.reservation.application.cmd.QueuePassedCmd;
import org.flowengine.reservation.application.cmd.QueueTakeCmd;
import org.flowengine.reservation.application.cmd.WaitingJoinCmd;
import org.flowengine.reservation.application.service.QueueApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 排队叫号与候补接口。
 * 20261007-chenweihua：手册 §1.4 冻结的 {@code /reservation/queue/**} 与
 * 功能方案 §9.3 的 {@code /reservation/waiting/{slotId}}。
 *
 * <p>两者收在一个类里：候补与叫号是同一个队列的两个阶段（候补是「排队等名额」，
 * 叫号是「排队等窗口」），共用队列序号与递补语义。分开实现会让「前面还有几位」
 * 在两个页面算出不同的数。
 */
@Slf4j
@RestController
@RequestMapping("/reservation")
@RequiredArgsConstructor
public class QueueController {

    private final QueueApplicationService queueService;

    /**
     * 现场取号。
     *
     * @param orderId 订单主键，已预约者必填（兼容请求体传参）
     * @param cmd     取号入参，未预约现场取号时用于指定服务
     * @return 票号
     */
    @PostMapping("/queue/ticket")
    public R<String> ticket(@RequestParam(required = false) String orderId,
                            @RequestBody(required = false) QueueTakeCmd cmd) {
        Long id = ReservationIds.optional(orderId, "订单ID");
        QueueTakeCmd effective = cmd == null
            ? new QueueTakeCmd(id, null, "default", null)
            : new QueueTakeCmd(id == null ? cmd.orderId() : id, cmd.serviceId(),
                cmd.queueType(), cmd.resourceId());
        return R.ok("取号成功", queueService.takeTicket(effective));
    }

    /**
     * 叫号。
     *
     * @param cmd 叫号入参
     */
    @SaCheckPermission("reservation:queue:call")
    @PostMapping("/queue/call")
    public R<Void> call(@RequestBody QueueCallCmd cmd) {
        queueService.call(cmd);
        return R.ok();
    }

    /**
     * 过号处理。
     *
     * @param cmd 过号入参
     */
    @SaCheckPermission("reservation:queue:call")
    @PostMapping("/queue/passed")
    public R<Void> passed(@RequestBody QueuePassedCmd cmd) {
        queueService.passed(cmd);
        return R.ok();
    }

    /**
     * 队列列表（大屏与现场指引）。
     *
     * @param queueType 队列类型，可空表示全部
     * @return 队列中的票
     */
    @GetMapping("/queue/list")
    public R<List<QueueTicketVO>> list(@RequestParam(required = false) String queueType) {
        return R.ok(queueService.queueList(queueType));
    }

    /**
     * 加入候补。
     *
     * @param slotId 时段主键
     * @param cmd    候补入参，可为空
     * @return 候补条目
     */
    @PostMapping("/waiting/{slotId}")
    public R<WaitingVO> joinWaiting(@PathVariable String slotId,
                                    @RequestBody(required = false) WaitingJoinCmd cmd) {
        Long id = ReservationIds.required(slotId, "时段ID");
        WaitingJoinCmd effective = new WaitingJoinCmd(id, cmd == null ? null : cmd.resourceId());
        return R.ok(queueService.joinWaiting(effective));
    }

    /**
     * 候补队列（某时段）。
     *
     * @param slotId 时段主键
     * @return 候补条目
     */
    @GetMapping("/waiting/list")
    public R<List<WaitingVO>> waitingList(@RequestParam String slotId) {
        return R.ok(queueService.listWaiting(ReservationIds.required(slotId, "时段ID")));
    }
}
