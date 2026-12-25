package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD9PaymentCallback;
import org.flowengine.system.domain.SysD9PaymentOrder;
import org.flowengine.system.domain.SysD9Reconciliation;
import org.flowengine.system.mapper.SysD9PaymentCallbackMapper;
import org.flowengine.system.mapper.SysD9PaymentOrderMapper;
import org.flowengine.system.mapper.SysD9ReconciliationMapper;
import org.flowengine.system.service.D9PaymentActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 支付资金治理：回调防篡改与防重放，资金动作必须人工审批并写事务内 Outbox。 */
@Service
@RequiredArgsConstructor
public class D9PaymentActionService implements D9PaymentActionPort {

    private static final Set<String> CHANNELS = Set.of("WECHAT_PAY", "ALIPAY", "OFFLINE", "BANK_TRANSFER");
    private static final Set<String> CALLBACK_EVENTS = Set.of("PAID", "REFUNDED", "FAILED");
    private static final long TIMESTAMP_MAX_SKEW_SECONDS = 300L;

    private final SysD9PaymentOrderMapper orderMapper;
    private final SysD9PaymentCallbackMapper callbackMapper;
    private final SysD9ReconciliationMapper reconciliationMapper;
    private final D9ActionSupport support;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createOrder(String orderNo, long amountCents, String channel,
                                           String requestKey, boolean aiOriginated) {
        String tenantId = support.requirePermission("system:payment:edit");
        String cleanOrderNo = requireText(orderNo, "订单号", 64);
        requirePositive(amountCents);
        if (channel == null || !CHANNELS.contains(channel)) {
            throw new ServiceException("[D9_PAYMENT_CHANNEL_INVALID] 支付渠道不在白名单内");
        }
        String key = support.requireRequestKey(requestKey);

        SysD9PaymentOrder existing = orderMapper.selectOne(new LambdaQueryWrapper<SysD9PaymentOrder>()
                .eq(SysD9PaymentOrder::getTenantId, tenantId)
                .eq(SysD9PaymentOrder::getRequestKey, key)
                .last("LIMIT 1"));
        if (existing != null) {
            return orderResult(existing, true);
        }
        SysD9PaymentOrder sameOrder = orderMapper.selectOne(new LambdaQueryWrapper<SysD9PaymentOrder>()
                .eq(SysD9PaymentOrder::getTenantId, tenantId)
                .eq(SysD9PaymentOrder::getOrderNo, cleanOrderNo)
                .last("LIMIT 1"));
        if (sameOrder != null) {
            throw new ServiceException("[D9_PAYMENT_ORDER_EXISTS] 订单号已存在");
        }

        SysD9PaymentOrder row = new SysD9PaymentOrder();
        row.setTenantId(tenantId);
        row.setOrderNo(cleanOrderNo);
        row.setAmountCents(amountCents);
        row.setCurrency("CNY");
        row.setChannel(channel);
        row.setStatus("CREATED");
        // 非人工创建的订单必须显式转人工接手，防止资金状态自动推进
        row.setHitlRequired(aiOriginated);
        row.setRequestKey(key);
        row.setCreatedBy(support.actorId());
        row.setCreatedAt(LocalDateTime.now());
        row.setUpdatedAt(row.getCreatedAt());
        orderMapper.insert(row);
        support.appendEvent("D9PaymentOrderCreated", "D9PaymentOrder", String.valueOf(row.getId()), tenantId,
                Map.of("orderNo", cleanOrderNo, "amountCents", amountCents, "channel", channel,
                        "status", "CREATED", "hitlRequired", row.getHitlRequired()));
        return orderResult(row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> handleCallback(String callbackId, String orderNo, String eventType,
                                              String payload, String timestamp, String signature, String secret) {
        String tenantId = support.requirePermission("system:payment:edit");
        String cleanCallbackId = requireText(callbackId, "回调ID", 128);
        String cleanOrderNo = requireText(orderNo, "订单号", 64);
        String cleanEventType = requireText(eventType, "回调事件类型", 40);
        if (!CALLBACK_EVENTS.contains(cleanEventType)) {
            throw new ServiceException("[D9_PAYMENT_CALLBACK_EVENT_INVALID] 回调事件类型非法");
        }
        String ts = String.valueOf(support.verifyTimestamp(timestamp, TIMESTAMP_MAX_SKEW_SECONDS));
        String safePayload = payload == null ? "" : payload;
        String canonical = support.canonical(tenantId, cleanCallbackId, cleanOrderNo, cleanEventType, ts, safePayload);
        // 先验签再查幂等，避免未授权请求探测已处理回调
        support.verifyHmac(secret, canonical, signature);

        SysD9PaymentCallback seen = callbackMapper.selectOne(new LambdaQueryWrapper<SysD9PaymentCallback>()
                .eq(SysD9PaymentCallback::getTenantId, tenantId)
                .eq(SysD9PaymentCallback::getCallbackId, cleanCallbackId)
                .last("LIMIT 1"));
        if (seen != null) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("replayed", true);
            out.put("callbackId", cleanCallbackId);
            out.put("status", seen.getStatus());
            return out;
        }

        SysD9PaymentOrder order = orderMapper.selectOne(new LambdaQueryWrapper<SysD9PaymentOrder>()
                .eq(SysD9PaymentOrder::getTenantId, tenantId)
                .eq(SysD9PaymentOrder::getOrderNo, cleanOrderNo)
                .last("LIMIT 1"));
        if (order == null || !tenantId.equals(order.getTenantId())) {
            throw new ServiceException("[D9_PAYMENT_ORDER_NOT_FOUND] 订单不存在或跨租户");
        }
        if ("PAID".equals(cleanEventType)) {
            // 支付成功只允许由 CREATED 单次推进，避免重复入账或状态回退
            if (!"CREATED".equals(order.getStatus())) {
                throw new ServiceException("[D9_PAYMENT_STATE_INVALID] 当前订单状态不允许确认支付");
            }
            order.setStatus("PAID");
            order.setUpdatedAt(LocalDateTime.now());
            orderMapper.updateById(order);
            support.appendEvent("D9PaymentPaid", "D9PaymentOrder", String.valueOf(order.getId()), tenantId,
                    Map.of("orderNo", cleanOrderNo, "amountCents", order.getAmountCents(), "callbackId", cleanCallbackId));
        }

        SysD9PaymentCallback row = new SysD9PaymentCallback();
        row.setTenantId(tenantId);
        row.setCallbackId(cleanCallbackId);
        row.setOrderNo(cleanOrderNo);
        row.setEventType(cleanEventType);
        row.setPayload(safePayload);
        row.setSignature(signature);
        row.setStatus("PROCESSED");
        row.setProcessedAt(LocalDateTime.now());
        row.setCreatedAt(row.getProcessedAt());
        callbackMapper.insert(row);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("callbackId", cleanCallbackId);
        out.put("orderNo", cleanOrderNo);
        out.put("eventType", cleanEventType);
        out.put("orderStatus", order.getStatus());
        out.put("status", "PROCESSED");
        out.put("replayed", false);
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> requestRefund(String orderNo, long amountCents, String requestKey,
                                             boolean aiOriginated, boolean humanApproved) {
        String tenantId = support.requirePermission("system:payment:edit");
        // 资金动作红线：非人工发起的流程不得触发退款
        if (aiOriginated) {
            throw new ServiceException("[D9_PAYMENT_AI_FUNDS_FORBIDDEN] 资金动作必须人工发起");
        }
        if (!humanApproved) {
            throw new ServiceException("[D9_PAYMENT_HITL_REQUIRED] 退款需人工审批");
        }
        String key = support.requireRequestKey(requestKey);
        requirePositive(amountCents);

        SysD9PaymentOrder existing = orderMapper.selectOne(new LambdaQueryWrapper<SysD9PaymentOrder>()
                .eq(SysD9PaymentOrder::getTenantId, tenantId)
                .eq(SysD9PaymentOrder::getRequestKey, key)
                .last("LIMIT 1"));
        if (existing != null) {
            // 幂等命中必须确实是已审批的退款，防止复用建单键跳过资金状态校验
            if ("REFUND_REQUESTED".equals(existing.getStatus())
                    && "APPROVED".equals(existing.getApprovalStatus())) {
                return orderResult(existing, true);
            }
            throw new ServiceException("[D9_PAYMENT_REQUEST_KEY_CONFLICT] 幂等键已被其它操作占用");
        }
        String cleanOrderNo = requireText(orderNo, "订单号", 64);
        SysD9PaymentOrder order = orderMapper.selectOne(new LambdaQueryWrapper<SysD9PaymentOrder>()
                .eq(SysD9PaymentOrder::getTenantId, tenantId)
                .eq(SysD9PaymentOrder::getOrderNo, cleanOrderNo)
                .last("LIMIT 1"));
        if (order == null || !tenantId.equals(order.getTenantId())) {
            throw new ServiceException("[D9_PAYMENT_ORDER_NOT_FOUND] 订单不存在或跨租户");
        }
        if (amountCents > order.getAmountCents()) {
            throw new ServiceException("[D9_PAYMENT_AMOUNT_EXCEEDS_ORDER] 退款金额超过订单金额");
        }
        if (!"PAID".equals(order.getStatus())) {
            throw new ServiceException("[D9_PAYMENT_STATE_INVALID] 仅已支付订单允许申请退款");
        }

        Long actor = support.actorId();
        order.setStatus("REFUND_REQUESTED");
        order.setApprovalStatus("APPROVED");
        order.setApprovedBy(actor);
        order.setRequestKey(key);
        order.setUpdatedAt(LocalDateTime.now());
        orderMapper.updateById(order);
        support.appendEvent("D9PaymentRefundApproved", "D9PaymentOrder", String.valueOf(order.getId()), tenantId,
                Map.of("orderNo", cleanOrderNo, "amountCents", amountCents,
                        "approvalStatus", "APPROVED", "approvedBy", actor == null ? 0L : actor));
        return orderResult(order, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> reconcile(String batchNo, String orderNo, long expectedCents, long actualCents) {
        String tenantId = support.requirePermission("system:payment:edit");
        String cleanBatchNo = requireText(batchNo, "对账批次号", 64);
        String cleanOrderNo = requireText(orderNo, "订单号", 64);
        if (expectedCents < 0 || actualCents < 0) {
            throw new ServiceException("[D9_PAYMENT_AMOUNT_INVALID] 对账金额不能为负数");
        }
        boolean mismatch = expectedCents != actualCents;
        String status = mismatch ? "MISMATCH" : "MATCHED";
        SysD9Reconciliation row = new SysD9Reconciliation();
        row.setTenantId(tenantId);
        row.setBatchNo(cleanBatchNo);
        row.setOrderNo(cleanOrderNo);
        row.setExpectedCents(expectedCents);
        row.setActualCents(actualCents);
        row.setMismatch(mismatch);
        row.setStatus(status);
        row.setCreatedAt(LocalDateTime.now());
        reconciliationMapper.insert(row);
        support.appendEvent("D9ReconciliationRecorded", "D9Reconciliation", String.valueOf(row.getId()), tenantId,
                Map.of("batchNo", cleanBatchNo, "orderNo", cleanOrderNo, "expectedCents", expectedCents,
                        "actualCents", actualCents, "mismatch", mismatch, "status", status));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("batchNo", cleanBatchNo);
        out.put("orderNo", cleanOrderNo);
        out.put("expectedCents", expectedCents);
        out.put("actualCents", actualCents);
        out.put("mismatch", mismatch);
        out.put("status", status);
        return out;
    }

    @Override
    public Map<String, Object> queryOrders(String status) {
        String tenantId = support.requirePermission("system:payment:query");
        List<SysD9PaymentOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<SysD9PaymentOrder>()
                .eq(SysD9PaymentOrder::getTenantId, tenantId)
                .eq(status != null && !status.isBlank(), SysD9PaymentOrder::getStatus, status)
                .orderByDesc(SysD9PaymentOrder::getCreatedAt));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orders", orders);
        out.put("count", orders.size());
        return out;
    }

    private void requirePositive(long amountCents) {
        if (amountCents <= 0) {
            throw new ServiceException("[D9_PAYMENT_AMOUNT_INVALID] 金额必须大于零");
        }
    }

    private String requireText(String value, String label, int maxLength) {
        String text = support.requireNonBlank(value, label);
        if (text.length() > maxLength) {
            throw new ServiceException("[D9_INVALID_PARAM] " + label + " 长度不能超过 " + maxLength);
        }
        return text;
    }

    private Map<String, Object> orderResult(SysD9PaymentOrder row, boolean idempotent) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", row.getId());
        out.put("orderNo", row.getOrderNo());
        out.put("amountCents", row.getAmountCents());
        out.put("channel", row.getChannel());
        out.put("status", row.getStatus());
        out.put("hitlRequired", row.getHitlRequired());
        out.put("approvalStatus", row.getApprovalStatus());
        out.put("approvedBy", row.getApprovedBy());
        out.put("requestKey", row.getRequestKey());
        out.put("idempotent", idempotent);
        return out;
    }
}
