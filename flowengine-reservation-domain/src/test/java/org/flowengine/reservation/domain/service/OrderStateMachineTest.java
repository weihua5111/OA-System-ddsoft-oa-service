package org.flowengine.reservation.domain.service;

import org.flowengine.reservation.domain.enums.OrderStatusEnum;
import org.flowengine.reservation.domain.valueobject.ServiceFlowConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 订单状态机测试
 * 20261007-chenweihua：状态机是全系统唯一的流转判定点，一旦判错就是线上数据错乱，
 * 所以这里按「全开 / 全关 / 混合」三类配置逐一断言每一步的落点与终态拒绝行为。
 *
 * <p>双Tag 与项目既有测试一致：dev 分组跑它，local 分组也跑它。
 * 只标一个会导致另一个 profile 下静默跳过——BUILD SUCCESS 但一个用例都没跑。
 */
@Tag("dev")
@Tag("local")
class OrderStateMachineTest {

    private final OrderStateMachine machine = new OrderStateMachine();

    /** 走完整十步的配置：每一步都要落回主链状态，不允许被短路 */
    private static final ServiceFlowConfig ALL_ON = ServiceFlowConfig.allEnabled();

    /** 全关配置：提交后应一路直达可服务状态 */
    private static final ServiceFlowConfig ALL_OFF =
        new ServiceFlowConfig(false, false, false, false, false, false, false, false, false);

    @Test
    @DisplayName("开关全开时，十步主链逐环节落点正确")
    void mainChainLandsOnEachStep() {
        assertEquals(OrderStatusEnum.SUBMITTED,
            machine.targetOf(OrderStatusEnum.DRAFT, OrderStateMachine.Action.SUBMIT, ALL_ON));
        assertEquals(OrderStatusEnum.ACCEPTED,
            machine.targetOf(OrderStatusEnum.SUBMITTED, OrderStateMachine.Action.ACCEPT, ALL_ON));
        assertEquals(OrderStatusEnum.ASSIGNED,
            machine.targetOf(OrderStatusEnum.ACCEPTED, OrderStateMachine.Action.DISPATCH, ALL_ON));
        assertEquals(OrderStatusEnum.PROVIDER_CONFIRMED,
            machine.targetOf(OrderStatusEnum.ASSIGNED, OrderStateMachine.Action.PROVIDER_CONFIRM, ALL_ON));
        // CONFIRMED 是申请人确认的结果态，needServiceForm 开着就继续推进到待填表单
        assertEquals(OrderStatusEnum.PENDING_SERVICE_FORM,
            machine.targetOf(OrderStatusEnum.PROVIDER_CONFIRMED, OrderStateMachine.Action.APPLICANT_CONFIRM, ALL_ON));
        assertEquals(OrderStatusEnum.READY,
            machine.targetOf(OrderStatusEnum.PENDING_SERVICE_FORM,
                OrderStateMachine.Action.SUBMIT_SERVICE_FORM, ALL_ON));
        assertEquals(OrderStatusEnum.SERVICING,
            machine.targetOf(OrderStatusEnum.READY, OrderStateMachine.Action.START, ALL_ON));
        assertEquals(OrderStatusEnum.FINISHED,
            machine.targetOf(OrderStatusEnum.SERVICING, OrderStateMachine.Action.FINISH, ALL_ON));
        assertEquals(OrderStatusEnum.RESULT_CONFIRMED,
            machine.targetOf(OrderStatusEnum.FINISHED, OrderStateMachine.Action.CONFIRM_RESULT, ALL_ON));
        assertEquals(OrderStatusEnum.COMPLETED,
            machine.targetOf(OrderStatusEnum.RESULT_CONFIRMED, OrderStateMachine.Action.REVIEW, ALL_ON));
    }

    @Test
    @DisplayName("九项全关时，提交后直达 READY（不再停在受理/派单/确认）")
    void allSwitchesOffSkipsToReady() {
        assertEquals(OrderStatusEnum.READY,
            machine.targetOf(OrderStatusEnum.DRAFT, OrderStateMachine.Action.SUBMIT, ALL_OFF));
    }

    @Test
    @DisplayName("九项全关时，服务结束直接归档 COMPLETED")
    void allSwitchesOffFinishesDirectly() {
        assertEquals(OrderStatusEnum.COMPLETED,
            machine.targetOf(OrderStatusEnum.SERVICING, OrderStateMachine.Action.FINISH, ALL_OFF));
    }

    @Test
    @DisplayName("提交只跨受理环节：needAccept 关时落到待派单，派单与否由受理动作决定")
    void submitOnlySkipsAcceptStep() {
        // 受理开着：提交后停在待受理
        assertEquals(OrderStatusEnum.SUBMITTED,
            machine.targetOf(OrderStatusEnum.DRAFT, OrderStateMachine.Action.SUBMIT,
                new ServiceFlowConfig(true, false, false, true, true, true, true, true, true)));
        // 受理关掉：提交直接到待派单（此时 needDispatch=true），不会越级跨到受约确认
        assertEquals(OrderStatusEnum.ACCEPTED,
            machine.targetOf(OrderStatusEnum.DRAFT, OrderStateMachine.Action.SUBMIT,
                new ServiceFlowConfig(false, true, false, true, true, true, true, true, true)));
    }

    @ParameterizedTest(name = "needDispatch={0}：受理落在 {1}")
    @CsvSource({
        "true,  ACCEPTED",
        "false, ASSIGNED"
    })
    @DisplayName("needDispatch 关闭时受理跳过派单直接定资源；开启时停在待派单")
    void acceptShortcutsByDispatch(boolean needDispatch, OrderStatusEnum expected) {
        ServiceFlowConfig flow = new ServiceFlowConfig(true, needDispatch, true, true, true, true, true, true, true);
        assertEquals(expected,
            machine.targetOf(OrderStatusEnum.SUBMITTED, OrderStateMachine.Action.ACCEPT, flow));
    }

    @Test
    @DisplayName("受理与派单都关闭时，受理一次动作连续跨过派单落到待受约确认")
    void acceptSkipsBothDispatchAndProvider() {
        ServiceFlowConfig flow = new ServiceFlowConfig(true, false, true, true, true, true, true, true, true);
        // 派单关 → 跨到 ASSIGNED；受约确认开 → 停在 ASSIGNED 等受约人确认
        assertEquals(OrderStatusEnum.ASSIGNED,
            machine.targetOf(OrderStatusEnum.SUBMITTED, OrderStateMachine.Action.ACCEPT, flow));
        // 受约确认也关 → 连续跨到 PROVIDER_CONFIRMED，等申请人确认
        ServiceFlowConfig bothOff = new ServiceFlowConfig(true, false, false, true, true, true, true, true, true);
        assertEquals(OrderStatusEnum.PROVIDER_CONFIRMED,
            machine.targetOf(OrderStatusEnum.SUBMITTED, OrderStateMachine.Action.ACCEPT, bothOff));
    }

    @ParameterizedTest(name = "needProviderConfirm({0})：派单落在 {1}")
    @CsvSource({
        "true,  ASSIGNED",
        "false, PROVIDER_CONFIRMED"
    })
    @DisplayName("needProviderConfirm 关闭时派单即视为已接受")
    void needProviderConfirmOffSkipsToApplicant(boolean need, OrderStatusEnum expected) {
        ServiceFlowConfig flow = new ServiceFlowConfig(true, true, need, true, true, true, true, true, true);
        assertEquals(expected,
            machine.targetOf(OrderStatusEnum.ACCEPTED, OrderStateMachine.Action.DISPATCH, flow));
    }

    @ParameterizedTest(name = "needServiceForm({0})：确认落在 {1}")
    @CsvSource({
        "true,  PENDING_SERVICE_FORM",
        "false, READY"
    })
    @DisplayName("needServiceForm 关闭时确认后直接可服务")
    void needServiceFormOffSkipsForm(boolean need, OrderStatusEnum expected) {
        ServiceFlowConfig flow = new ServiceFlowConfig(true, true, true, true, need, true, true, true, true);
        assertEquals(expected,
            machine.targetOf(OrderStatusEnum.PROVIDER_CONFIRMED,
                OrderStateMachine.Action.APPLICANT_CONFIRM, flow));
    }

    @ParameterizedTest(name = "needResultConfirm/needReview={0}/{1}：服务结束落在 {2}")
    @CsvSource({
        "true,  true,  FINISHED",
        "true,  false, FINISHED",
        "false, true,  RESULT_CONFIRMED",
        "false, false, COMPLETED"
    })
    @DisplayName("结果确认与评价开关的四种组合落点各不相同")
    void finishShortcutsByResultAndReview(boolean needResult, boolean needReview, OrderStatusEnum expected) {
        ServiceFlowConfig flow = new ServiceFlowConfig(true, true, true, true, true, true, true, needResult, needReview);
        assertEquals(expected,
            machine.targetOf(OrderStatusEnum.SERVICING, OrderStateMachine.Action.FINISH, flow));
    }

    @Test
    @DisplayName("需缴费的服务提交后先落待支付，缴费后进受理")
    void payGateBeforeSubmitted() {
        assertEquals(OrderStatusEnum.PENDING_PAYMENT, machine.submitTarget(true));
        assertEquals(OrderStatusEnum.SUBMITTED, machine.submitTarget(false));
        assertEquals(OrderStatusEnum.SUBMITTED,
            machine.targetOf(OrderStatusEnum.PENDING_PAYMENT, OrderStateMachine.Action.PAY, ALL_ON));
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatusEnum.class, names = {"CANCELLED", "REJECTED", "NOSHOW", "EXPIRED", "COMPLETED"})
    @DisplayName("终态拒绝一切业务流转（状态不可逆跳）")
    void terminalStatusRejectsEveryAction(OrderStatusEnum terminal) {
        for (OrderStateMachine.Action action : OrderStateMachine.Action.values()) {
            assertNull(machine.targetOf(terminal, action, ALL_ON),
                "终态 " + terminal.getCode() + " 不应接受动作 " + action);
        }
    }

    @Test
    @DisplayName("过号态不可直接继续流转，须先由应用层处理过号事件")
    void passedStatusRejectsActions() {
        for (OrderStateMachine.Action action : OrderStateMachine.Action.values()) {
            assertNull(machine.targetOf(OrderStatusEnum.PASSED, action, ALL_ON));
        }
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatusEnum.class, names = {"SUBMITTED", "SERVICING", "COMPLETED", "CANCELLED"})
    @DisplayName("状态与动作不匹配时返回 null，交由调用方抛业务异常")
    void mismatchedActionReturnsNull(OrderStatusEnum current) {
        assertNull(machine.targetOf(current, OrderStateMachine.Action.SUBMIT, ALL_ON));
    }

    @Test
    @DisplayName("可取消集合不含已服务与已归档状态")
    void cancellableExcludesFulfilledStatuses() {
        assertTrue(machine.cancellableStatuses().contains(OrderStatusEnum.CONFIRMED));
        assertTrue(!machine.cancellableStatuses().contains(OrderStatusEnum.SERVICING));
        assertTrue(!machine.cancellableStatuses().contains(OrderStatusEnum.FINISHED));
        assertTrue(!machine.cancellableStatuses().contains(OrderStatusEnum.COMPLETED));
    }

    @Test
    @DisplayName("可改约集合含已确认未服务的状态，不含未成立与服务中状态")
    void reschedulableBoundaries() {
        assertTrue(machine.reschedulableStatuses().contains(OrderStatusEnum.CONFIRMED));
        assertTrue(machine.reschedulableStatuses().contains(OrderStatusEnum.READY));
        assertTrue(!machine.reschedulableStatuses().contains(OrderStatusEnum.SUBMITTED));
        assertTrue(!machine.reschedulableStatuses().contains(OrderStatusEnum.SERVICING));
    }

    @Test
    @DisplayName("签到只在预约成立后到服务开始前允许")
    void checkinBoundaries() {
        assertNotNull(machine.targetOf(OrderStatusEnum.CONFIRMED, OrderStateMachine.Action.CHECKIN, ALL_ON));
        assertNotNull(machine.targetOf(OrderStatusEnum.READY, OrderStateMachine.Action.CHECKIN, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.SERVICING, OrderStateMachine.Action.CHECKIN, ALL_ON));
        assertNull(machine.targetOf(OrderStatusEnum.ASSIGNED, OrderStateMachine.Action.CHECKIN, ALL_ON));
    }

    @Test
    @DisplayName("审批与支付共用提交后的前置闸口，都落 submitted")
    void approvalAndPayBothLandOnSubmitted() {
        assertEquals(OrderStatusEnum.SUBMITTED,
            machine.targetOf(OrderStatusEnum.PENDING_PAYMENT, OrderStateMachine.Action.APPROVE, ALL_ON));
    }

    @Test
    @DisplayName("按步骤号单调递增，异常终态为 -1")
    void stepNoIsMonotonic() {
        assertEquals(0, OrderStatusEnum.DRAFT.getStepNo());
        assertEquals(11, OrderStatusEnum.COMPLETED.getStepNo());
        assertEquals(-1, OrderStatusEnum.CANCELLED.getStepNo());
        assertTrue(OrderStatusEnum.SUBMITTED.getStepNo() < OrderStatusEnum.ACCEPTED.getStepNo());
    }
}