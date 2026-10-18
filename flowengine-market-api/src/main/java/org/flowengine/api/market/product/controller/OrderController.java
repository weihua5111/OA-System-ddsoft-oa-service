package org.flowengine.api.market.product.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.api.market.product.dto.*;
import org.flowengine.api.market.product.service.IOrderAppService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 订单管理接口
 *
 * @author 陈伟华
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/market/product/order")
@Tag(name = "订单管理", description = "订单管理接口")
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class OrderController {

    private final IOrderAppService orderAppService;

    /**
     * 获取订单列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取订单列表")
    public R<OrderListResp> list(@Valid OrderQueryDTO query) {
        OrderListResp resp = orderAppService.listOrders(query);
        return R.ok(resp);
    }

    /**
     * 获取订单详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取订单详情")
    public R<OrderDTO> detail(
            @Parameter(description = "订单ID") @PathVariable String id) {
        OrderDTO detail = orderAppService.getOrderDetail(id);
        return R.ok(detail);
    }

    /**
     * 支付订单
     */
    @PostMapping("/pay")
    @Operation(summary = "支付订单")
    public R<Void> pay(@Valid @RequestBody OrderPayDTO dto) {
        orderAppService.payOrder(dto);
        return R.ok();
    }

    /**
     * 退款订单
     */
    @SaCheckPermission("market:order:edit")
    @PostMapping("/refund")
    @Operation(summary = "退款订单")
    public R<Void> refund(@Valid @RequestBody OrderRefundDTO dto) {
        orderAppService.refundOrder(dto);
        return R.ok();
    }

    /**
     * 核销订单
     */
    @SaCheckPermission("market:order:writeoff:add")
    @PostMapping("/writeoff")
    @Operation(summary = "核销订单")
    public R<Void> writeoff(@Valid @RequestBody OrderWriteoffDTO dto) {
        orderAppService.writeoffOrder(dto);
        return R.ok();
    }

    /**
     * 取消订单
     */
    @PostMapping("/{id}/cancel")
    @Operation(summary = "取消订单")
    public R<Void> cancel(
            @Parameter(description = "订单ID") @PathVariable String id,
            @Parameter(description = "取消原因") @RequestParam(required = false) String reason) {
        orderAppService.cancelOrder(id, reason);
        return R.ok();
    }

    /**
     * 导出订单
     */
    @SaCheckPermission("market:order:list")
    @PostMapping("/export")
    @Operation(summary = "导出订单")
    public void export(@Valid OrderQueryDTO query, HttpServletResponse response) {
        orderAppService.exportOrders(query, response);
    }

    /**
     * 获取订单统计
     */
    @SaCheckPermission("market:order:list")
    @GetMapping("/statistics")
    @Operation(summary = "获取订单统计")
    public R<OrderStatisticsDTO> statistics(
            @Parameter(description = "开始时间") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束时间") @RequestParam(required = false) String endDate) {
        OrderStatisticsDTO stat = orderAppService.getOrderStatistics(startDate, endDate);
        return R.ok(stat);
    }

    // ==================== 字典接口 ====================

    /**
     * 获取订单状态下拉列表
     */
    @GetMapping("/dict/status")
    @Operation(summary = "获取订单状态下拉列表")
    public R<List<DictDTO>> statusDict() {
        List<DictDTO> dict = orderAppService.getStatusDict();
        return R.ok(dict);
    }

    /**
     * 获取支付状态下拉列表
     */
    @GetMapping("/dict/payStatus")
    @Operation(summary = "获取支付状态下拉列表")
    public R<List<DictDTO>> payStatusDict() {
        List<DictDTO> dict = orderAppService.getPayStatusDict();
        return R.ok(dict);
    }

    /**
     * 获取支付方式下拉列表
     */
    @GetMapping("/dict/payMethod")
    @Operation(summary = "获取支付方式下拉列表")
    public R<List<DictDTO>> payMethodDict() {
        List<DictDTO> dict = orderAppService.getPayMethodDict();
        return R.ok(dict);
    }
}
