package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.api.vo.AccessVerifyResultVO;
import org.flowengine.reservation.api.vo.QrRefreshVO;
import org.flowengine.reservation.api.vo.QrVerifyResultVO;
import org.flowengine.reservation.application.cmd.AccessVerifyCmd;
import org.flowengine.reservation.application.service.CredentialApplicationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 门禁核验接口。
 * 20261007-chenweihua：P0 §1.4 冻结——三个端点全部匿名（{@code @SaIgnore}）：
 * 核验主体是闸机/核验终端与访客手机，没有登录态。
 * 安全面由业务规则兜底：token 不可推测 + 短时效 + 一次性核销 + 全量留痕。
 */
@Slf4j
@RestController
@RequestMapping("/reservation")
@RequiredArgsConstructor
public class AccessController {

    private final CredentialApplicationService credentialService;
    private final HttpServletRequest request;

    /** 扫码落地页（动态二维码 URL 指向这里，匿名可开） */
    @SaIgnore
    @GetMapping("/qr/{dynamicToken}")
    public R<QrVerifyResultVO> qr(@PathVariable String dynamicToken) {
        return R.ok(credentialService.verifyQr(dynamicToken));
    }

    /**
     * 刷新动态码（前端凭证页按 dynamicRefreshSec 周期调用）。
     * 挂在 /reservation/qr 前缀（P0 冻结字面），但要求登录态——
     * 刷新是持证人的操作，与下方匿名三端点不同，不标 @SaIgnore。
     */
    @PostMapping("/qr/refresh/{orderId}")
    public R<QrRefreshVO> refresh(@PathVariable String orderId) {
        return R.ok(credentialService.refreshDynamicToken(Long.valueOf(orderId.trim())));
    }

    /** 门禁核验（闸机/核验端调用）。入参 P0 冻结：token/dynamicToken/idNo/gateId/verifyMode/deviceIp */
    @SaIgnore
    @PostMapping("/access/verify")
    public R<AccessVerifyResultVO> verify(@RequestBody AccessVerifyCmd cmd) {
        return R.ok(credentialService.accessVerify(cmd));
    }

    /** 出场核销（闸机出场扫码）。入参 P0 冻结：{orderId, gateId} */
    @SaIgnore
    @PostMapping("/access/checkout")
    public R<AccessVerifyResultVO> checkout(@RequestBody CheckoutCmd cmd) {
        // 出场留痕：显式带上闸机/终端来源 IP，access_log 可还原「从哪个出口离开」
        String deviceIp = request == null ? null : request.getRemoteAddr();
        return R.ok(credentialService.checkout(cmd == null ? null : cmd.getOrderId(),
                cmd == null ? null : cmd.getGateId(), deviceIp));
    }

    /** checkout 专用入参（复用 AccessVerifyCmd 会把 orderId 误挂到 token 语义上，独立声明更清晰） */
    @Data
    public static class CheckoutCmd {
        private Long orderId;
        private Long gateId;
    }
}
