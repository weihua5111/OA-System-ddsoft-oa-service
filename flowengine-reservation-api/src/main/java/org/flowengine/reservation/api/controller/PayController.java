package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.api.vo.OrderPayVO;
import org.flowengine.reservation.application.cmd.PayConfirmCmd;
import org.flowengine.reservation.application.cmd.PayRefundCmd;
import org.flowengine.reservation.application.service.PayApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 支付与退费接口。
 * 20261007-chenweihua：手册 §1.4 冻结 {@code /reservation/pay/**}，
 * 权限码 {@code reservation:pay:confirm} / {@code reservation:pay:refund}。
 *
 * <p>本期只做线下收款确认与退费触发，不接三方支付网关——线上支付涉及回调验签、
 * 幂等、对账，属于支付子域的完整交付范围；运行域先把「待支付 → 已支付」这一步打通，
 * 线上渠道接入时只需替换支付子域的实现，本控制器与路径都不用改。
 */
@Slf4j
@RestController
@RequestMapping("/reservation/pay")
@RequiredArgsConstructor
public class PayController {

    private final PayApplicationService payService;

    /**
     * 线下收款确认。
     *
     * @param cmd 收款入参
     */
    @SaCheckPermission("reservation:pay:confirm")
    @PostMapping("/confirm")
    public R<Void> confirm(@RequestBody PayConfirmCmd cmd) {
        payService.confirm(cmd);
        return R.ok();
    }

    /**
     * 退费。
     *
     * @param cmd 退费入参
     */
    @SaCheckPermission("reservation:pay:refund")
    @PostMapping("/refund")
    public R<Void> refund(@RequestBody PayRefundCmd cmd) {
        payService.refund(cmd);
        return R.ok();
    }

    /**
     * 订单支付流水（详情页支付区块）。
     *
     * @param orderId 订单主键
     * @return 流水列表
     */
    @SaCheckPermission("reservation:pay:confirm")
    @GetMapping("/list")
    public R<List<OrderPayVO>> list(@RequestParam String orderId) {
        return R.ok(payService.listPay(ReservationIds.required(orderId, "订单ID")));
    }
}
