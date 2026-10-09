package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.api.vo.OrderDetailVO;
import org.flowengine.reservation.api.vo.OrderVO;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.application.cmd.DispatchTransferCmd;
import org.flowengine.reservation.application.cmd.OrderAcceptCmd;
import org.flowengine.reservation.application.cmd.OrderApprovalCmd;
import org.flowengine.reservation.application.cmd.OrderCancelCmd;
import org.flowengine.reservation.application.cmd.OrderConfirmCmd;
import org.flowengine.reservation.application.cmd.OrderRescheduleCmd;
import org.flowengine.reservation.application.cmd.OrderSubmitCmd;
import org.flowengine.reservation.application.service.OrderApplicationService;
import org.flowengine.reservation.domain.valueobject.OrderPageQuery;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 预约单接口。
 * 20261007-chenweihua：手册 §1.4 冻结的 A3 主入口——路径挂 {@code /reservation/order/**}，
 * 权限码 {@code reservation:order:*}，分页参数 {@code pageNum/pageSize} 从 1 开始。
 *
 * <p>本类只做「参数接收 → 转发 → 组装返回」，不写任何业务规则。
 * 所有校验与状态判定都在应用层与领域层，这样同一条规则不会因为多了一个入口就被写两遍。
 */
@Slf4j
@RestController("reservationOrderController")
@RequestMapping("/reservation/order")
@RequiredArgsConstructor
public class OrderController {

    private final OrderApplicationService orderService;

    /**
     * 提交预约申请。
     *
     * @param cmd 下单入参
     * @return 订单主键（字符串）
     */
    @SaCheckPermission("reservation:order:add")
    @PostMapping("/submit")
    public R<String> submit(@RequestBody OrderSubmitCmd cmd) {
        // 用 R.ok(msg, data) 而不是 R.ok(data)：R 有两个重载，R.ok(String) 会把
        // 字符串当成提示消息塞进 msg 而 data 仍为 null，前端取值拿到 undefined
        return R.ok("预约提交成功", orderService.submit(cmd));
    }

    /**
     * 预约单分页（台账）。
     *
     * @return 分页结果
     */
    @SaCheckPermission("reservation:order:list")
    @GetMapping("/page")
    public R<PageResultVO<OrderVO>> page(
        @RequestParam(defaultValue = "1") Integer pageNum,
        @RequestParam(defaultValue = "20") Integer pageSize,
        @RequestParam(required = false) String bizForm,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String orderNo,
        @RequestParam(required = false) String applicantName,
        @RequestParam(required = false) String deptId,
        @RequestParam(required = false) String serviceId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        OrderPageQuery query = OrderPageQuery.builder()
            .bizForm(bizForm)
            .status(status)
            .orderNo(orderNo)
            .applicantName(applicantName)
            .deptId(ReservationIds.optional(deptId, "部门ID"))
            .serviceId(ReservationIds.optional(serviceId, "服务ID"))
            .dateFrom(dateFrom == null ? null : dateFrom.atStartOfDay())
            .dateTo(dateTo == null ? null : dateTo.plusDays(1).atStartOfDay())
            .build();
        return R.ok(orderService.page(query, pageNum, pageSize));
    }

    /**
     * 我的预约（申请人视角）。
     * 20261007-chenweihua：与台账共用分页实现，只是把数据范围收敛到「与我相关」。
     * 单开一个路径而不是让前端传 mine=true，是因为「我的」是权限语义而非筛选条件，
     * 用筛选参数表达会让越权风险随每个新入口扩散。
     *
     * @return 分页结果
     */
    @GetMapping("/my")
    public R<PageResultVO<OrderVO>> my(
        @RequestParam(defaultValue = "1") Integer pageNum,
        @RequestParam(defaultValue = "20") Integer pageSize,
        @RequestParam(required = false) String bizForm,
        @RequestParam(required = false) String status) {
        OrderPageQuery query = OrderPageQuery.builder()
            .bizForm(bizForm)
            .status(status)
            .relatedUserId(currentUserId())
            .build();
        return R.ok(orderService.page(query, pageNum, pageSize));
    }

    /**
     * 预约详情（进度 + 时间轴 + 可执行动作）。
     *
     * @param id 订单主键
     * @return 详情
     */
    @SaCheckPermission("reservation:order:query")
    @GetMapping("/{id}")
    public R<OrderDetailVO> detail(@PathVariable String id) {
        return R.ok(orderService.detail(ReservationIds.required(id, "订单ID")));
    }

    /** 取消预约 */
    @SaCheckPermission("reservation:order:cancel")
    @PostMapping("/cancel")
    public R<Void> cancel(@RequestBody OrderCancelCmd cmd) {
        orderService.cancel(cmd);
        return R.ok();
    }

    /** 改约 */
    @SaCheckPermission("reservation:order:reschedule")
    @PostMapping("/reschedule")
    public R<Void> reschedule(@RequestBody OrderRescheduleCmd cmd) {
        orderService.reschedule(cmd);
        return R.ok();
    }

    /** 审批（通过 / 驳回） */
    @SaCheckPermission("reservation:order:approval")
    @PostMapping("/approval")
    public R<Void> approval(@RequestBody OrderApprovalCmd cmd) {
        orderService.approval(cmd);
        return R.ok();
    }

    /**
     * 受理 / 受理驳回。
     * 20261009-audit 补齐：验收清单要求 submitted→accepted（受理）与 submitted→rejected（驳回）
     * 两个动作，此前无接口可触发。权限码复用 approval（同属管理员对订单的处置）。
     */
    @SaCheckPermission("reservation:order:approval")
    @PostMapping("/accept")
    public R<Void> accept(@RequestBody OrderAcceptCmd cmd) {
        orderService.accept(cmd);
        return R.ok();
    }

    /** 确认（受约人确认 / 申请人确认 / 结果确认，由状态自动推断） */
    @SaCheckPermission("reservation:order:confirm")
    @PostMapping("/confirm")
    public R<Void> confirm(@RequestBody OrderConfirmCmd cmd) {
        orderService.confirm(cmd);
        return R.ok();
    }

    /**
     * 转派。
     * 20261007-chenweihua：权限码与派单一致（都是「决定谁来做这单」），
     * 单开一个 order:transfer 权限会让派单员多做一次授权申请才能用同一个能力。
     */
    @SaCheckPermission("reservation:workbench:dispatch")
    @PostMapping("/transfer")
    public R<Void> transfer(@RequestBody DispatchTransferCmd cmd) {
        orderService.transfer(cmd);
        return R.ok();
    }

    /**
     * 管理员重开（唯一的逆向流转，强制填写原因）。
     *
     * @param id     订单主键
     * @param reason 重开原因
     */
    @SaCheckPermission("reservation:order:approval")
    @PostMapping("/{id}/reopen")
    public R<Void> reopen(@PathVariable String id, @RequestParam String reason) {
        orderService.reopen(ReservationIds.required(id, "订单ID"), reason);
        return R.ok();
    }

    private Long currentUserId() {
        try {
            return org.flowengine.common.satoken.utils.LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}
