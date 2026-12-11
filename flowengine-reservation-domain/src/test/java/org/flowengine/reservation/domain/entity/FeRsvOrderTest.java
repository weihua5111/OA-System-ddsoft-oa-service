package org.flowengine.reservation.domain.entity;

import org.flowengine.reservation.domain.enums.OrderStatusEnum;
import org.flowengine.reservation.domain.valueobject.ServiceBookingProfile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 预约单实体的领域规则测试。
 *
 * <p>这些规则原先散在 OrderApplicationService 的 reopen/buildOrder/confirm/cancel 里，
 * 搬进实体后任何入口都过同一套判定。本测试锁住搬迁后的行为与搬迁前逐字一致——
 * 包括缺省文案与分支边界，因为前端可能按文案提示，改字等于改对外表现。
 */
@Tag("dev")
class FeRsvOrderTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 12, 10, 0);

    // ---------- needsReoccupy ----------

    @Test
    void 取消与驳回重开需要重新占位() {
        assertTrue(FeRsvOrder.needsReoccupy(OrderStatusEnum.CANCELLED));
        assertTrue(FeRsvOrder.needsReoccupy(OrderStatusEnum.REJECTED));
    }

    @Test
    void 其余状态重开一律不重占防止重复占用() {
        // 爽约/过期/过号不改库存（名额仍算在这张单上），再占一次会从超卖修成超占
        for (OrderStatusEnum status : OrderStatusEnum.values()) {
            if (status == OrderStatusEnum.CANCELLED || status == OrderStatusEnum.REJECTED) {
                continue;
            }
            assertFalse(FeRsvOrder.needsReoccupy(status),
                    "状态 " + status.getCode() + " 未释放过库存，重开不得再占");
        }
    }

    // ---------- applySlaIfNeeded ----------

    @Test
    void 需审批时按提前分钟数推截止并置未告警() {
        FeRsvOrder order = new FeRsvOrder().setBizForm("booking");
        ServiceBookingProfile profile = ServiceBookingProfile.builder()
                .needApproval(true).leadTimeMin(45).build();
        order.applySlaIfNeeded(profile, NOW);
        assertEquals(NOW.plusMinutes(45), order.getSlaFirstResponseDue());
        assertEquals("0", order.getSlaWarned());
    }

    @Test
    void 提前分钟数非正时缺省三十分钟() {
        for (int lead : new int[]{0, -5}) {
            FeRsvOrder order = new FeRsvOrder().setBizForm("booking");
            order.applySlaIfNeeded(ServiceBookingProfile.builder()
                    .needApproval(true).leadTimeMin(lead).build(), NOW);
            assertEquals(NOW.plusMinutes(30), order.getSlaFirstResponseDue(),
                    "leadTimeMin=" + lead + " 应缺省 30 分钟");
        }
    }

    @Test
    void 工单与报修形态即使无需审批也推截止() {
        for (String bizForm : new String[]{"workorder", "repair"}) {
            FeRsvOrder order = new FeRsvOrder().setBizForm(bizForm);
            order.applySlaIfNeeded(ServiceBookingProfile.builder()
                    .needApproval(false).leadTimeMin(60).build(), NOW);
            assertEquals(NOW.plusMinutes(60), order.getSlaFirstResponseDue(),
                    "形态 " + bizForm + " 必须落 SLA 截止");
            assertEquals("0", order.getSlaWarned());
        }
    }

    @Test
    void 普通预约无需审批时不落截止也不动告警标记() {
        FeRsvOrder order = new FeRsvOrder().setBizForm("booking").setSlaWarned("1");
        order.applySlaIfNeeded(ServiceBookingProfile.builder()
                .needApproval(false).leadTimeMin(45).build(), NOW);
        assertNull(order.getSlaFirstResponseDue());
        assertEquals("1", order.getSlaWarned(), "不触发 SLA 时不得覆盖既有告警标记");
    }

    // ---------- inferConfirmType ----------

    @Test
    void 三个状态各推断出对应确认类型() {
        assertEquals("provider", FeRsvOrder.inferConfirmType(OrderStatusEnum.ASSIGNED));
        assertEquals("applicant", FeRsvOrder.inferConfirmType(OrderStatusEnum.PROVIDER_CONFIRMED));
        assertEquals("result", FeRsvOrder.inferConfirmType(OrderStatusEnum.FINISHED));
    }

    @Test
    void 其余状态不支持确认返回空() {
        for (OrderStatusEnum status : OrderStatusEnum.values()) {
            if (status == OrderStatusEnum.ASSIGNED || status == OrderStatusEnum.PROVIDER_CONFIRMED
                    || status == OrderStatusEnum.FINISHED) {
                continue;
            }
            assertNull(FeRsvOrder.inferConfirmType(status),
                    "状态 " + status.getCode() + " 不应支持确认");
        }
    }

    // ---------- joinReason ----------

    @Test
    void 类型与理由齐备时用中文冒号拼接() {
        assertEquals("时间冲突：临时有事", FeRsvOrder.joinReason("时间冲突", "临时有事"));
    }

    @Test
    void 只有类型时理由缺省为类型本身() {
        assertEquals("时间冲突", FeRsvOrder.joinReason("时间冲突", null));
        assertEquals("时间冲突", FeRsvOrder.joinReason("时间冲突", "   "));
    }

    @Test
    void 只有理由时直接用理由() {
        assertEquals("临时有事", FeRsvOrder.joinReason(null, "临时有事"));
        assertEquals("临时有事", FeRsvOrder.joinReason("  ", "临时有事"));
    }

    @Test
    void 两者都缺时缺省用户取消() {
        assertEquals("用户取消", FeRsvOrder.joinReason(null, null));
        assertEquals("用户取消", FeRsvOrder.joinReason("", "   "));
    }
}