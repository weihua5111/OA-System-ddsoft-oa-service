package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.api.vo.DispatchCandidateVO;
import org.flowengine.reservation.api.vo.DispatchResultVO;
import org.flowengine.reservation.api.vo.GrabPoolItemVO;
import org.flowengine.reservation.api.vo.OrderVO;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.application.cmd.DispatchCmd;
import org.flowengine.reservation.application.cmd.GrabClaimCmd;
import org.flowengine.reservation.application.service.DispatchApplicationService;
import org.flowengine.reservation.application.service.OrderApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 工作台与派单接口。
 * 20261007-chenweihua：手册 §1.4 冻结的路径分别是 {@code /reservation/workbench/**}、
 * {@code /reservation/dispatch/**}、{@code /reservation/grab/**}。
 *
 * <p>三个前缀收在一个类里，是因为它们服务同一批人（派单员）与同一件事（把这单交给谁），
 * 权限码也高度重合；拆成三个类会让「派单员能做什么」散在三处，改权限时要翻三个文件。
 */
@Slf4j
@RestController
@RequestMapping("/reservation")
@RequiredArgsConstructor
public class WorkbenchController {

    private final OrderApplicationService orderService;
    private final DispatchApplicationService dispatchService;

    /**
     * 工作台待办分页。
     *
     * @param tab pending_accept 待受理 / pending_dispatch 待派单 / sla_warn 超时预警
     * @return 分页结果
     */
    @SaCheckPermission("reservation:workbench:view")
    @GetMapping("/workbench/pending")
    public R<PageResultVO<OrderVO>> pending(
        @RequestParam(defaultValue = "1") Integer pageNum,
        @RequestParam(defaultValue = "20") Integer pageSize,
        @RequestParam(defaultValue = "pending_accept") String tab,
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String bizForm) {
        return R.ok(orderService.workbenchPending(tab, keyword, bizForm, pageNum, pageSize));
    }

    /** 人工派单 */
    @SaCheckPermission("reservation:workbench:dispatch")
    @PostMapping("/dispatch/manual")
    public R<Void> manual(@RequestBody DispatchCmd cmd) {
        dispatchService.manual(cmd);
        return R.ok();
    }

    /**
     * 自动派单。
     * 20261007-chenweihua：返回三态结果而不是「成功/失败」——无人可派是规则链的正常分支，
     * 前端需要据此显示「已进抢单池」或「需人工派单」，而不是笼统的「派单失败」。
     *
     * @param orderId 订单主键
     * @return 派单结果
     */
    @SaCheckPermission("reservation:workbench:dispatch")
    @PostMapping("/dispatch/auto")
    public R<DispatchResultVO> auto(@RequestParam String orderId) {
        return R.ok(dispatchService.auto(ReservationIds.required(orderId, "订单ID")));
    }

    /**
     * 派单候选列表（派单弹窗用）。
     *
     * @param orderId 订单主键
     * @return 候选列表
     */
    @SaCheckPermission("reservation:workbench:dispatch")
    @GetMapping("/dispatch/candidates")
    public R<List<DispatchCandidateVO>> candidates(@RequestParam String orderId) {
        return R.ok(dispatchService.candidates(ReservationIds.required(orderId, "订单ID")));
    }

    /** 抢单 */
    @SaCheckPermission("reservation:grab:claim")
    @PostMapping("/grab/claim")
    public R<Void> claim(@RequestBody GrabClaimCmd cmd) {
        dispatchService.grabClaim(cmd);
        return R.ok();
    }

    /**
     * 催办（P3-12）。
     * 20261007-chenweihua：权限码独立于 {@code workbench:dispatch}——能转派的人
     * 未必被授权去催人，反之亦然。手册 §1.4 的权限清单里两者也是分开列的。
     *
     * @param taskId 待办主键
     * @param reason 催办说明，可空
     */
    @SaCheckPermission("reservation:workbench:urge")
    @PostMapping("/workbench/{taskId}/urge")
    public R<Void> urge(@PathVariable String taskId,
                        @RequestParam(required = false) String reason) {
        dispatchService.urge(ReservationIds.required(taskId, "待办ID"), reason);
        return R.ok();
    }

    /**
     * 抢单池列表。
     *
     * @param limit 条数上限
     * @return 在池中的单
     */
    @SaCheckPermission("reservation:grab:claim")
    @GetMapping("/grab/pool")
    public R<List<GrabPoolItemVO>> pool(@RequestParam(required = false) Integer limit) {
        return R.ok(dispatchService.grabPool(limit));
    }
}
