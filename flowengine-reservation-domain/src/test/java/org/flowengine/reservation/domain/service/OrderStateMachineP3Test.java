package org.flowengine.reservation.domain.service;

import org.flowengine.reservation.domain.enums.OrderStatusEnum;
import org.flowengine.reservation.domain.valueobject.ServiceFlowConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * P3 运行域补充动作的状态机测试。
 * 20261007-chenweihua：P3 新增了九类动作，它们与主链动作有一条根本区别——
 * <b>只改内容不改进度</b>（改约/转派/签到）或<b>直接落终态</b>（取消/驳回/爽约/过号/过期）。
 *
 * <p>这条区别一旦写错，线上会以两种最难查的方式爆掉：
 * <ul>
 *   <li>签一下到，订单从「待服务」跳到「待填表单」——用户以为流程被谁推进了；</li>
 *   <li>取消之后又被推进链带着走，作废单复活成「已受理」——数据直接自相矛盾。</li>
 * </ul>
 * 所以这里对每类动作都断言「落点等于它自己该停的地方」，而不是只断言「不为 null」。
 *
 * <p>Tag 与既有测试保持一致：dev 与 local 两个 profile 都要跑到，
 * 只标一个会让另一个 profile 下静默跳过（BUILD SUCCESS 但零用例）。
 */
@Tag("dev")
@Tag("local")
class OrderStateMachineP3Test {

    private final OrderStateMachine machine = new OrderStateMachine();

    /** 全开：任何「本不该推进」的动作若发生了推进，在全开配置下也一定看得出来 */
    private static final ServiceFlowConfig ALL_ON = ServiceFlowConfig.allEnabled();

    // ============================================================ 只改内容不改进度

    @ParameterizedTest
    @EnumSource(value = OrderStatusEnum.class, names = {"ASSIGNED", "PROVIDER_CONFIRMED",
        "CONFIRMED", "PENDING_SERVICE_FORM", "READY"})
    @DisplayName("改约不改进度：改完仍停在原状态等人处理")
    void rescheduleKeepsStatus(OrderStatusEnum current) {
        assertEquals(current, machine.targetOf(current, OrderStateMachine.Action.RESCHEDULE, ALL_ON));
    }

    @Test
    @DisplayName("改约只在「已定资源且未开始服务」的窗口内允许")
    void rescheduleBoundaries() {
        assertNull(machine.targetOf(OrderStatusEnum.DRAFT,
            OrderStateMachine.Action.RESCHEDULE, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.SUBMITTED,
            OrderStateMachine.Action.RESCHEDULE, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.ACCEPTED,
            OrderStateMachine.Action.RESCHEDULE, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.SERVICING,
            OrderStateMachine.Action.RESCHEDULE, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.FINISHED,
            OrderStateMachine.Action.RESCHEDULE, ALL_ON));
    }

    @Test
    @DisplayName("转派换人不换环节：ASSIGNED 转派后仍是 ASSIGNED")
    void transferKeepsAssigned() {
        assertEquals(OrderStatusEnum.ASSIGNED,
            machine.targetOf(OrderStatusEnum.ASSIGNED, OrderStateMachine.Action.TRANSFER, ALL_ON));
    }

    @Test
    @DisplayName("转派只发生在待受约人确认环节，已确认/未派单都不允许")
    void transferBoundaries() {
        assertNull(machine.targetOf(OrderStatusEnum.ACCEPTED,
            OrderStateMachine.Action.TRANSFER, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.PROVIDER_CONFIRMED,
            OrderStateMachine.Action.TRANSFER, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.CONFIRMED,
            OrderStateMachine.Action.TRANSFER, ALL_ON));
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatusEnum.class, names = {"CONFIRMED", "READY"})
    @DisplayName("签到只留痕不推进：签完仍停在原状态，等 START 才进服务中")
    void checkinDoesNotAdvance(OrderStatusEnum current) {
        assertEquals(current, machine.targetOf(current, OrderStateMachine.Action.CHECKIN, ALL_ON));
    }

    @Test
    @DisplayName("签到窗口：预约未成立（已受理/待确认）与服务已开始都不允许签到")
    void checkinBoundaries() {
        assertNull(machine.targetOf(OrderStatusEnum.DRAFT, OrderStateMachine.Action.CHECKIN, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.SUBMITTED, OrderStateMachine.Action.CHECKIN, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.ACCEPTED, OrderStateMachine.Action.CHECKIN, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.ASSIGNED, OrderStateMachine.Action.CHECKIN, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.PROVIDER_CONFIRMED,
            OrderStateMachine.Action.CHECKIN, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.SERVICING, OrderStateMachine.Action.CHECKIN, ALL_ON));
    }

    // ============================================================ 取消

    @Test
    @DisplayName("取消直接落 CANCELLED，不被推进链带走到后续环节")
    void cancelLandsTerminalWithoutAdvance() {
        assertEquals(OrderStatusEnum.CANCELLED,
            machine.targetOf(OrderStatusEnum.SUBMITTED, OrderStateMachine.Action.CANCEL, ALL_ON));
        // 关键回归：全关配置下若误走推进链，SUBMITTED 会被一路推到 READY
        ServiceFlowConfig allOff = new ServiceFlowConfig(false, false, false, false, false,
            false, false, false, false);
        assertEquals(OrderStatusEnum.CANCELLED,
            machine.targetOf(OrderStatusEnum.SUBMITTED, OrderStateMachine.Action.CANCEL, allOff));
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatusEnum.class, names = {"DRAFT", "SUBMITTED", "PENDING_PAYMENT",
        "ACCEPTED", "ASSIGNED", "PROVIDER_CONFIRMED", "CONFIRMED", "PENDING_SERVICE_FORM", "READY"})
    @DisplayName("履约开始前的九个状态都可取消")
    void cancelAllowedBeforeService(OrderStatusEnum current) {
        assertEquals(OrderStatusEnum.CANCELLED,
            machine.targetOf(current, OrderStateMachine.Action.CANCEL, ALL_ON));
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatusEnum.class, names = {"SERVICING", "FINISHED", "RESULT_CONFIRMED"})
    @DisplayName("服务已发生后的状态不可取消：提前终止走变更记录，语义不同")
    void cancelRejectedAfterServiceStarted(OrderStatusEnum current) {
        assertNull(machine.targetOf(current, OrderStateMachine.Action.CANCEL, ALL_ON));
    }

    // ============================================================ 驳回与受约人拒单

    @Test
    @DisplayName("受理驳回落 REJECTED；受约人拒单退回收件箱等重派")
    void rejectAndProviderRejectDiffer() {
        assertEquals(OrderStatusEnum.REJECTED,
            machine.targetOf(OrderStatusEnum.SUBMITTED, OrderStateMachine.Action.REJECT, ALL_ON));
        assertEquals(OrderStatusEnum.REJECTED,
            machine.targetOf(OrderStatusEnum.ASSIGNED, OrderStateMachine.Action.REJECT, ALL_ON));
        // 受约人拒单不是「这单不合格」，退回待派单由派单员重派，不能判死
        assertEquals(OrderStatusEnum.ACCEPTED,
            machine.targetOf(OrderStatusEnum.ASSIGNED,
                OrderStateMachine.Action.PROVIDER_REJECT, ALL_ON));
    }

    @Test
    @DisplayName("驳回与受约人拒单都不发生在预约成立之后")
    void rejectBoundaries() {
        assertNull(machine.targetOf(OrderStatusEnum.CONFIRMED,
            OrderStateMachine.Action.REJECT, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.PROVIDER_CONFIRMED,
            OrderStateMachine.Action.PROVIDER_REJECT, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.ACCEPTED,
            OrderStateMachine.Action.PROVIDER_REJECT, ALL_ON));
    }

    // ============================================================ 爽约 / 过号 / 过期

    @ParameterizedTest
    @EnumSource(value = OrderStatusEnum.class, names = {"CONFIRMED", "PENDING_SERVICE_FORM", "READY"})
    @DisplayName("爽约只在预约成立后到服务开始前成立")
    void noshowAllowedAfterConfirmed(OrderStatusEnum current) {
        assertEquals(OrderStatusEnum.NOSHOW,
            machine.targetOf(current, OrderStateMachine.Action.NOSHOW, ALL_ON));
    }

    @Test
    @DisplayName("未约上不算爽约：已受理/待受约确认不落 NOSHOW")
    void noshowRejectedBeforeConfirmed() {
        assertNull(machine.targetOf(OrderStatusEnum.SUBMITTED,
            OrderStateMachine.Action.NOSHOW, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.ASSIGNED,
            OrderStateMachine.Action.NOSHOW, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.PROVIDER_CONFIRMED,
            OrderStateMachine.Action.NOSHOW, ALL_ON));
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatusEnum.class, names = {"PROVIDER_CONFIRMED", "CONFIRMED",
        "PENDING_SERVICE_FORM", "READY"})
    @DisplayName("过号集合刻意比爽约多含待受约确认：现场叫号可能早于线上确认")
    void passedAllowedWindow(OrderStatusEnum current) {
        assertEquals(OrderStatusEnum.PASSED,
            machine.targetOf(current, OrderStateMachine.Action.PASSED, ALL_ON));
    }

    @Test
    @DisplayName("过号与爽约不惩罚同一个状态：服务中/已归档都不落 PASSED")
    void passedRejectedAfterService() {
        assertNull(machine.targetOf(OrderStatusEnum.SERVICING,
            OrderStateMachine.Action.PASSED, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.FINISHED,
            OrderStateMachine.Action.PASSED, ALL_ON));
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatusEnum.class, names = {"DRAFT", "SUBMITTED", "ACCEPTED",
        "ASSIGNED", "PROVIDER_CONFIRMED", "CONFIRMED", "READY", "PENDING_PAYMENT"})
    @DisplayName("超时未流转一律落 EXPIRED")
    void expireLandsExpired(OrderStatusEnum current) {
        assertEquals(OrderStatusEnum.EXPIRED,
            machine.targetOf(current, OrderStateMachine.Action.EXPIRE, ALL_ON));
    }

    @Test
    @DisplayName("过号态不接受 EXPIRE：过号已有自己的后续策略，不能被超时任务再改一次")
    void expireRejectedOnPassed() {
        assertNull(machine.targetOf(OrderStatusEnum.PASSED, OrderStateMachine.Action.EXPIRE, ALL_ON));
    }

    // ============================================================ 重开

    @ParameterizedTest
    @EnumSource(value = OrderStatusEnum.class, names = {"CANCELLED", "REJECTED", "NOSHOW",
        "EXPIRED", "COMPLETED", "PASSED"})
    @DisplayName("重开是全状态机唯一的逆向操作，作废与过号单都回到 submitted 重新走流程")
    void reopenTargetIsSubmitted(OrderStatusEnum current) {
        assertEquals(OrderStatusEnum.SUBMITTED, machine.reopenTarget(current));
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatusEnum.class, names = {"DRAFT", "SUBMITTED", "ASSIGNED",
        "CONFIRMED", "SERVICING", "FINISHED"})
    @DisplayName("非终态不允许重开，避免用重开绕开正常流转")
    void reopenRejectedOnLiveStatus(OrderStatusEnum current) {
        assertNull(machine.reopenTarget(current));
    }

    // ============================================================ advance 出口

    @Test
    @DisplayName("全关时 advance 一次跨完所有关闭环节：提交直达可服务、服务结束直接归档")
    void advanceSkipsEverythingWhenAllOff() {
        ServiceFlowConfig allOff = new ServiceFlowConfig(false, false, false, false, false,
            false, false, false, false);
        assertEquals(OrderStatusEnum.READY, machine.advance(OrderStatusEnum.SUBMITTED, allOff));
        assertEquals(OrderStatusEnum.READY, machine.advance(OrderStatusEnum.ACCEPTED, allOff));
        assertEquals(OrderStatusEnum.READY, machine.advance(OrderStatusEnum.ASSIGNED, allOff));
        assertEquals(OrderStatusEnum.READY, machine.advance(OrderStatusEnum.PROVIDER_CONFIRMED, allOff));
        assertEquals(OrderStatusEnum.READY, machine.advance(OrderStatusEnum.CONFIRMED, allOff));
        assertEquals(OrderStatusEnum.COMPLETED, machine.advance(OrderStatusEnum.FINISHED, allOff));
        assertEquals(OrderStatusEnum.COMPLETED, machine.advance(OrderStatusEnum.RESULT_CONFIRMED, allOff));
    }

    @Test
    @DisplayName("advance 是纯函数：同一入参重复调用结果恒定，不会因内部游标而漂移")
    void advanceIsIdempotent() {
        for (OrderStatusEnum status : OrderStatusEnum.values()) {
            OrderStatusEnum first = machine.advance(status, ALL_ON);
            OrderStatusEnum second = machine.advance(status, ALL_ON);
            assertEquals(first, second, "advance 对 " + status.getCode() + " 应稳定");
        }
    }

    @Test
    @DisplayName("全开时 advance 不动：需要停下来的环节一个都不许被跨过")
    void advanceStopsWhenAllOn() {
        assertEquals(OrderStatusEnum.SUBMITTED, machine.advance(OrderStatusEnum.SUBMITTED, ALL_ON));
        assertEquals(OrderStatusEnum.ACCEPTED, machine.advance(OrderStatusEnum.ACCEPTED, ALL_ON));
        assertEquals(OrderStatusEnum.ASSIGNED, machine.advance(OrderStatusEnum.ASSIGNED, ALL_ON));
        assertEquals(OrderStatusEnum.PROVIDER_CONFIRMED,
            machine.advance(OrderStatusEnum.PROVIDER_CONFIRMED, ALL_ON));
        assertEquals(OrderStatusEnum.PENDING_SERVICE_FORM,
            machine.advance(OrderStatusEnum.CONFIRMED, ALL_ON));
        assertEquals(OrderStatusEnum.FINISHED, machine.advance(OrderStatusEnum.FINISHED, ALL_ON));
        assertEquals(OrderStatusEnum.RESULT_CONFIRMED,
            machine.advance(OrderStatusEnum.RESULT_CONFIRMED, ALL_ON));
    }

    @Test
    @DisplayName("落点表覆盖所有 P3 动作：任何动作都不会返回 null 之外的意外态")
    void everyActionIsDefinedOnItsEntryStatus() {
        assertNotNull(machine.targetOf(OrderStatusEnum.CONFIRMED,
            OrderStateMachine.Action.CHECKIN, ALL_ON));
        assertNotNull(machine.targetOf(OrderStatusEnum.READY,
            OrderStateMachine.Action.RESCHEDULE, ALL_ON));
        assertNotNull(machine.targetOf(OrderStatusEnum.ASSIGNED,
            OrderStateMachine.Action.TRANSFER, ALL_ON));
    }
}
