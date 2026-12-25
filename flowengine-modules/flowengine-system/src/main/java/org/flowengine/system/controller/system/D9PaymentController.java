package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.D9PaymentActionPort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 支付资金治理 API：订单、回调验签、人工审批退款与对账差异。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d9/payment")
public class D9PaymentController {

    private final D9PaymentActionPort port;

    @SaCheckPermission("system:payment:edit")
    @PostMapping("/orders")
    public R<Map<String, Object>> createOrder(@RequestBody Map<String, Object> body) {
        return R.ok(port.createOrder(str(body.get("orderNo")), longVal(body.get("amountCents")),
                str(body.get("channel")), str(body.get("requestKey")),
                Boolean.TRUE.equals(body.get("aiOriginated"))));
    }

    @SaCheckPermission("system:payment:edit")
    @PostMapping("/callbacks")
    public R<Map<String, Object>> handleCallback(@RequestBody Map<String, Object> body) {
        return R.ok(port.handleCallback(str(body.get("callbackId")), str(body.get("orderNo")),
                str(body.get("eventType")), str(body.get("payload")), str(body.get("timestamp")),
                str(body.get("signature")), str(body.get("secret"))));
    }

    @SaCheckPermission("system:payment:edit")
    @PostMapping("/refunds")
    public R<Map<String, Object>> requestRefund(@RequestBody Map<String, Object> body) {
        return R.ok(port.requestRefund(str(body.get("orderNo")), longVal(body.get("amountCents")),
                str(body.get("requestKey")), Boolean.TRUE.equals(body.get("aiOriginated")),
                Boolean.TRUE.equals(body.get("humanApproved"))));
    }

    @SaCheckPermission("system:payment:edit")
    @PostMapping("/reconcile")
    public R<Map<String, Object>> reconcile(@RequestBody Map<String, Object> body) {
        return R.ok(port.reconcile(str(body.get("batchNo")), str(body.get("orderNo")),
                longVal(body.get("expectedCents")), longVal(body.get("actualCents"))));
    }

    @SaCheckPermission("system:payment:query")
    @GetMapping("/orders")
    public R<Map<String, Object>> queryOrders(@RequestParam(required = false) String status) {
        return R.ok(port.queryOrders(status));
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private long longVal(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return value == null || String.valueOf(value).isBlank() ? 0L : Long.parseLong(String.valueOf(value));
    }
}
