package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.application.service.OrderApplicationService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 受约人工作台接口。
 * 20261007-chenweihua：功能方案 §9.3 的 {@code POST /reservation/provider/{taskId}/handle}。
 *
 * <p>受约人端以「待办」为入口而不是以「订单」为入口——一个受约人同时手上有若干单，
 * 他关心的是「现在该我做什么」，而不是「订单表里有什么」。因此路径用 taskId 而非 orderId。
 *
 * <p>权限码 {@code reservation:provider:handle} 与派单员的 {@code workbench:dispatch} 分开：
 * 受约人能接单/拒单，但不能把单派给别人（转派除外，那是他自己的单不想做时的正常出口）。
 */
@Slf4j
@RestController
@RequestMapping("/reservation/provider")
@RequiredArgsConstructor
public class ProviderController {

    private final OrderApplicationService orderService;

    /**
     * 处理受约人待办。
     *
     * @param taskId   待办主键
     * @param action   accept 接单 / reject 拒单 / transfer 转派
     * @param opinion  意见或拒单原因
     * @param toUserId 转派目标，action=transfer 时必填
     */
    @SaCheckPermission("reservation:provider:handle")
    @PostMapping("/{taskId}/handle")
    public R<Void> handle(@PathVariable String taskId,
                          @RequestParam String action,
                          @RequestParam(required = false) String opinion,
                          @RequestParam(required = false) String toUserId) {
        orderService.handleTask(ReservationIds.required(taskId, "待办ID"), action, opinion,
            ReservationIds.optional(toUserId, "受约人ID"));
        return R.ok();
    }
}
