package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysD9PaymentCallback;
import org.flowengine.system.domain.SysD9PaymentOrder;
import org.flowengine.system.domain.SysD9Reconciliation;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD9PaymentCallbackMapper;
import org.flowengine.system.mapper.SysD9PaymentOrderMapper;
import org.flowengine.system.mapper.SysD9ReconciliationMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D9-03-01 支付资金治理：验签防重放、幂等、人工审批与对账差异。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D9PaymentActionServiceTest {

    @Mock SysD9PaymentOrderMapper orderMapper;
    @Mock SysD9PaymentCallbackMapper callbackMapper;
    @Mock SysD9ReconciliationMapper reconciliationMapper;
    @Mock SysEventOutboxMapper outboxMapper;

    private D9PaymentActionService service() {
        D8ActionSupport d8 = new D8ActionSupport(outboxMapper, new ObjectMapper());
        return new D9PaymentActionService(orderMapper, callbackMapper, reconciliationMapper, new D9ActionSupport(d8));
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    private String signature(String callbackId, String orderNo, String eventType, String ts, String payload, String secret) {
        D9ActionSupport support = new D9ActionSupport(new D8ActionSupport(outboxMapper, new ObjectMapper()));
        return support.hmacSha256(secret,
                support.canonical("000000", callbackId, orderNo, eventType, ts, payload));
    }

    @Test
    void createOrderShouldSetHitlRequiredAndEmitOutbox() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:payment:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().createOrder("ORD-1", 1200L, "WECHAT_PAY", "req-create-1", true);
            assertEquals("CREATED", out.get("status"));
            assertEquals(true, out.get("hitlRequired"));
            assertEquals(false, out.get("idempotent"));
            ArgumentCaptor<SysD9PaymentOrder> cap = ArgumentCaptor.forClass(SysD9PaymentOrder.class);
            verify(orderMapper).insert(cap.capture());
            assertEquals(1200L, cap.getValue().getAmountCents());
            assertEquals("CNY", cap.getValue().getCurrency());
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D9PaymentOrderCreated", ev.getValue().getEventType());
        }
    }

    @Test
    void createOrderDuplicateRequestKeyShouldBeIdempotent() {
        SysD9PaymentOrder row = new SysD9PaymentOrder();
        row.setId(3L);
        row.setTenantId("000000");
        row.setOrderNo("ORD-1");
        row.setAmountCents(1200L);
        row.setChannel("WECHAT_PAY");
        row.setStatus("CREATED");
        row.setHitlRequired(false);
        row.setRequestKey("req-create-1");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:payment:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(orderMapper.selectOne(any())).thenReturn(row);
            Map<String, Object> out = service().createOrder("ORD-1", 1200L, "WECHAT_PAY", "req-create-1", false);
            assertEquals(3L, out.get("id"));
            assertEquals(true, out.get("idempotent"));
            verify(orderMapper, never()).insert(any(SysD9PaymentOrder.class));
            verify(outboxMapper, never()).insert(any(SysEventOutbox.class));
        }
    }

    @Test
    void createOrderShouldRejectInvalidChannelAndAmount() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:payment:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException badChannel = assertThrows(ServiceException.class,
                    () -> service().createOrder("ORD-1", 100L, "CASH", "req-1", false));
            assertTrue(badChannel.getMessage().contains("D9_PAYMENT_CHANNEL_INVALID"));
            ServiceException badAmount = assertThrows(ServiceException.class,
                    () -> service().createOrder("ORD-1", 0L, "ALIPAY", "req-1", false));
            assertTrue(badAmount.getMessage().contains("D9_PAYMENT_AMOUNT_INVALID"));
            verify(orderMapper, never()).insert(any(SysD9PaymentOrder.class));
        }
    }

    @Test
    void callbackShouldVerifySignatureAdvancePaidAndKeepSignatureOnly() {
        SysD9PaymentOrder order = new SysD9PaymentOrder();
        order.setId(5L);
        order.setTenantId("000000");
        order.setOrderNo("ORD-1");
        order.setAmountCents(1200L);
        order.setStatus("CREATED");
        String ts = String.valueOf(Instant.now().getEpochSecond());
        String payload = "{\"tradeNo\":\"T-1\"}";
        String secret = "top-secret-key";
        String sig = signature("CB-1", "ORD-1", "PAID", ts, payload, secret);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:payment:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(orderMapper.selectOne(any())).thenReturn(order);
            Map<String, Object> out = service().handleCallback("CB-1", "ORD-1", "PAID", payload, ts, sig, secret);
            assertEquals("PAID", out.get("orderStatus"));
            assertEquals(false, out.get("replayed"));
            ArgumentCaptor<SysD9PaymentCallback> cb = ArgumentCaptor.forClass(SysD9PaymentCallback.class);
            verify(callbackMapper).insert(cb.capture());
            assertEquals(sig, cb.getValue().getSignature());
            assertFalse(cb.getValue().getPayload().contains(secret));
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D9PaymentPaid", ev.getValue().getEventType());
            assertFalse(ev.getValue().getPayload().contains(secret));
        }
    }

    @Test
    void callbackReplayShouldReturnReplayedTrue() {
        SysD9PaymentCallback seen = new SysD9PaymentCallback();
        seen.setCallbackId("CB-1");
        seen.setStatus("PROCESSED");
        String ts = String.valueOf(Instant.now().getEpochSecond());
        String secret = "top-secret-key";
        String sig = signature("CB-1", "ORD-1", "PAID", ts, "{}", secret);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:payment:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(callbackMapper.selectOne(any())).thenReturn(seen);
            Map<String, Object> out = service().handleCallback("CB-1", "ORD-1", "PAID", "{}", ts, sig, secret);
            assertEquals(true, out.get("replayed"));
            verify(orderMapper, never()).selectOne(any());
            verify(callbackMapper, never()).insert(any(SysD9PaymentCallback.class));
        }
    }

    @Test
    void callbackShouldRejectTamperedPayloadAndExpiredTimestamp() {
        String ts = String.valueOf(Instant.now().getEpochSecond());
        String secret = "top-secret-key";
        String sig = signature("CB-1", "ORD-1", "PAID", ts, "{\"amount\":100}", secret);
        String expiredTs = String.valueOf(Instant.now().getEpochSecond() - 600);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:payment:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException tampered = assertThrows(ServiceException.class,
                    () -> service().handleCallback("CB-1", "ORD-1", "PAID", "{\"amount\":999}",
                            ts, sig, secret));
            assertTrue(tampered.getMessage().contains("D9_SIGNATURE_INVALID"));
            ServiceException expired = assertThrows(ServiceException.class,
                    () -> service().handleCallback("CB-1", "ORD-1", "PAID", "{\"amount\":100}",
                            expiredTs, sig, secret));
            assertTrue(expired.getMessage().contains("D9_SIGNATURE_EXPIRED"));
            verify(callbackMapper, never()).insert(any(SysD9PaymentCallback.class));
            verify(orderMapper, never()).updateById(any(SysD9PaymentOrder.class));
        }
    }

    @Test
    void aiOriginatedRefundShouldBeForbidden() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:payment:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().requestRefund("ORD-1", 500L, "req-refund-1", true, true));
            assertTrue(ex.getMessage().contains("D9_PAYMENT_AI_FUNDS_FORBIDDEN"));
            verify(orderMapper, never()).updateById(any(SysD9PaymentOrder.class));
        }
    }

    @Test
    void refundWithoutHumanApprovalShouldRequireHitl() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:payment:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().requestRefund("ORD-1", 500L, "req-refund-1", false, false));
            assertTrue(ex.getMessage().contains("D9_PAYMENT_HITL_REQUIRED"));
            verify(orderMapper, never()).updateById(any(SysD9PaymentOrder.class));
        }
    }

    @Test
    void humanApprovedRefundShouldUpdateOrderAndEmitApprovedEvent() {
        SysD9PaymentOrder order = new SysD9PaymentOrder();
        order.setId(5L);
        order.setTenantId("000000");
        order.setOrderNo("ORD-1");
        order.setAmountCents(1200L);
        order.setChannel("ALIPAY");
        order.setStatus("PAID");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:payment:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            // 首次按 requestKey 查幂等应为空，第二次按订单号查到 PAID 订单
            when(orderMapper.selectOne(any())).thenReturn(null, order);
            Map<String, Object> out = service().requestRefund("ORD-1", 500L, "req-refund-1", false, true);
            assertEquals("REFUND_REQUESTED", out.get("status"));
            assertEquals("APPROVED", out.get("approvalStatus"));
            assertEquals(1L, out.get("approvedBy"));
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D9PaymentRefundApproved", ev.getValue().getEventType());
        }
    }

    @Test
    void reconcileMismatchShouldRecordAndEmitEvent() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:payment:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().reconcile("BATCH-1", "ORD-1", 1200L, 1000L);
            assertEquals(true, out.get("mismatch"));
            assertEquals("MISMATCH", out.get("status"));
            ArgumentCaptor<SysD9Reconciliation> cap = ArgumentCaptor.forClass(SysD9Reconciliation.class);
            verify(reconciliationMapper).insert(cap.capture());
            assertEquals(true, cap.getValue().getMismatch());
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D9ReconciliationRecorded", ev.getValue().getEventType());
        }
    }

    @Test
    void queryOrdersShouldFilterByTenantAndStatusWithoutSecrets() {
        SysD9PaymentOrder order = new SysD9PaymentOrder();
        order.setId(5L);
        order.setTenantId("000000");
        order.setOrderNo("ORD-1");
        order.setStatus("PAID");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:payment:query"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(orderMapper.selectList(any())).thenReturn(List.of(order));
            Map<String, Object> out = service().queryOrders("PAID");
            assertEquals(1, out.get("count"));
            assertEquals(List.of(order), out.get("orders"));
            assertFalse(out.toString().contains("secret"));
            assertFalse(out.toString().contains("signature"));
        }
    }
}
