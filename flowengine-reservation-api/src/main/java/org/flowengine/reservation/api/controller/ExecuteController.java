package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.api.vo.ExecuteVO;
import org.flowengine.reservation.application.cmd.ExecuteSubmitCmd;
import org.flowengine.reservation.application.cmd.ResultConfirmCmd;
import org.flowengine.reservation.application.cmd.ResultSubmitCmd;
import org.flowengine.reservation.application.cmd.ReviewSubmitCmd;
import org.flowengine.reservation.application.cmd.ServiceFormCmd;
import org.flowengine.reservation.application.service.FulfillApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 服务执行 / 服务记录 / 服务结果 / 评价接口。
 * 20261007-chenweihua：四组路径同属「履约」这一件事，故收在一个类里，
 * 用类级 {@code @RequestMapping("/reservation")} 加方法级完整路径表达。
 *
 * <p><b>路径里的 orderId 以路径参数为准</b>：请求体里可能也带 orderId（前端两处都填），
 * 若两处不一致，以路径为准——路径是前端路由的直接产物，拼错的概率远低于手填的表单体。
 * 忽略这个差异会导致「改了 URL 里的 id 但提交到了另一张单」，属于最难排查的一类问题。
 */
@Slf4j
@RestController
@RequestMapping("/reservation")
@RequiredArgsConstructor
public class ExecuteController {

    private final FulfillApplicationService fulfillService;

    /**
     * 服务执行页数据（三段表单 schema + 签到态 + 已填内容）。
     *
     * @param orderId 订单主键
     * @return 执行页数据
     */
    @SaCheckPermission("reservation:order:execute")
    @GetMapping("/execute/detail")
    public R<ExecuteVO> detail(@RequestParam String orderId) {
        return R.ok(fulfillService.executeDetail(ReservationIds.required(orderId, "订单ID")));
    }

    /**
     * 执行提交（服务表单 / 开始服务 / 结束并录结果）。
     *
     * @param cmd 执行入参
     */
    @SaCheckPermission("reservation:order:execute")
    @PostMapping("/execute/submit")
    public R<Void> submit(@RequestBody ExecuteSubmitCmd cmd) {
        fulfillService.executeSubmit(cmd);
        return R.ok();
    }

    /**
     * 提交服务记录（功能方案 §9.3 的独立入口）。
     *
     * @param orderId 订单主键
     * @param cmd     服务表单入参，可为空（空体视为暂存）
     */
    @SaCheckPermission("reservation:record:add")
    @PostMapping("/record/{orderId}")
    public R<Void> record(@PathVariable String orderId,
                          @RequestBody(required = false) ServiceFormCmd cmd) {
        Long id = ReservationIds.required(orderId, "订单ID");
        ServiceFormCmd effective = new ServiceFormCmd(id,
            cmd == null ? null : cmd.serviceData(), cmd == null ? null : cmd.attachments());
        fulfillService.submitRecord(effective);
        return R.ok();
    }

    /**
     * 提交服务结果。
     *
     * @param orderId 订单主键
     * @param cmd     结果入参，可为空
     */
    @SaCheckPermission("reservation:result:add")
    @PostMapping("/result/{orderId}")
    public R<Void> result(@PathVariable String orderId,
                          @RequestBody(required = false) ResultSubmitCmd cmd) {
        Long id = ReservationIds.required(orderId, "订单ID");
        ResultSubmitCmd effective = new ResultSubmitCmd(id,
            cmd == null ? null : cmd.resultType(),
            cmd == null ? null : cmd.resultSummary(),
            cmd == null ? null : cmd.resultDetail(),
            cmd == null ? null : cmd.costAmount(),
            cmd == null ? null : cmd.attachments());
        fulfillService.submitResult(effective);
        return R.ok();
    }

    /**
     * 申请人确认服务结果。
     *
     * @param orderId 订单主键
     * @param cmd     确认入参，可为空（空体视为确认通过）
     */
    @SaCheckPermission("reservation:result:confirm")
    @PostMapping("/result/{orderId}/confirm")
    public R<Void> confirmResult(@PathVariable String orderId,
                                 @RequestBody(required = false) ResultConfirmCmd cmd) {
        Long id = ReservationIds.required(orderId, "订单ID");
        ResultConfirmCmd effective = new ResultConfirmCmd(id,
            cmd == null ? Boolean.TRUE : cmd.accepted(),
            cmd == null ? null : cmd.rejectReason());
        fulfillService.confirmResult(effective);
        return R.ok();
    }

    /**
     * 提交评价。
     *
     * @param orderId 订单主键
     * @param cmd     评价入参
     */
    @SaCheckPermission("reservation:review:add")
    @PostMapping("/review/{orderId}")
    public R<Void> review(@PathVariable String orderId, @RequestBody ReviewSubmitCmd cmd) {
        Long id = ReservationIds.required(orderId, "订单ID");
        ReviewSubmitCmd effective = new ReviewSubmitCmd(id, cmd.targetType(), cmd.targetId(),
            cmd.overallScore(), cmd.scores(), cmd.tags(), cmd.content(), cmd.anonymous());
        fulfillService.submitReview(effective);
        return R.ok();
    }
}
