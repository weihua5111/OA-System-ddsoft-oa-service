package org.flowengine.workflow.domain.service;

import org.flowengine.workflow.domain.model.user.StepSignUserRow;
import org.flowengine.workflow.domain.service.IProcessRejectDomainService.BackResult;
import org.flowengine.workflow.domain.service.IProcessRejectDomainService.BackValidationResult;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 回退场景纯规则行为锁定测试。
 *
 * <p>20261212-chenweihua：规则原在 ProcessRejectApplicationService（类型名/日志文案/
 * rejectType 归一化）与 ProcessRejectDomainServiceImpl.validateBackPermission。
 * 锁住：校验顺序（实例存在 → 状态 → 待办人）、逐字文案、退回待办判定
 * dealStatus 必须严格为 0（null 不算待办，与加签口径刻意不同）、
 * 状态为 null 时沿用既有拆箱 NPE、前置校验失败不触发待办查询（Supplier 惰性）。
 */
@Tag("dev")
class ProcessRejectRulesTest {

    private static StepSignUserRow row(String userId, Integer dealStatus) {
        return new StepSignUserRow(userId, 2, dealStatus, "t1");
    }

    private static BackResult result(int backType, String fromStepName, String toStepName, String toUserName) {
        return new BackResult(true, backType, "s1", fromStepName, "s2", toStepName,
                "u2", toUserName, null, "ok");
    }

    // ---------- validateBack ----------

    @Test
    void 实例不存在拒绝且不触发待办查询() {
        AtomicInteger queries = new AtomicInteger();
        BackValidationResult r = ProcessRejectRules.validateBack(false, null,
                () -> { queries.incrementAndGet(); return List.of(); }, "u1");
        assertFalse(r.valid());
        assertEquals("流程实例不存在", r.message());
        assertEquals(0, queries.get());
    }

    @Test
    void 状态非进行中拒绝且不触发待办查询() {
        AtomicInteger queries = new AtomicInteger();
        for (int status : new int[]{0, 3, 9}) {
            BackValidationResult r = ProcessRejectRules.validateBack(true, status,
                    () -> { queries.incrementAndGet(); return List.of(); }, "u1");
            assertFalse(r.valid());
            assertEquals("流程状态不允许退回操作", r.message());
        }
        assertEquals(0, queries.get());
    }

    @Test
    void 状态为null时沿用既有拆箱空指针不做静默放行() {
        assertThrows(NullPointerException.class,
                () -> ProcessRejectRules.validateBack(true, null, List::of, "u1"));
    }

    @Test
    void 状态一或二且本人在待办且严格未办时通过() {
        for (int status : new int[]{1, 2}) {
            BackValidationResult r = ProcessRejectRules.validateBack(true, status,
                    () -> List.of(row("u1", 0)), "u1");
            assertTrue(r.valid());
            assertNull(r.message());
        }
    }

    @Test
    void dealStatus为null不算待办与加签口径刻意不同() {
        BackValidationResult r = ProcessRejectRules.validateBack(true, 1,
                () -> List.of(row("u1", null)), "u1");
        assertFalse(r.valid());
        assertEquals("当前用户不在待办列表中，无权退回", r.message());
    }

    @Test
    void 非本人或已办行拒绝且文案逐字一致() {
        BackValidationResult other = ProcessRejectRules.validateBack(true, 1,
                () -> List.of(row("u2", 0)), "u1");
        assertFalse(other.valid());
        assertEquals("当前用户不在待办列表中，无权退回", other.message());

        BackValidationResult done = ProcessRejectRules.validateBack(true, 1,
                () -> List.of(row("u1", 1)), "u1");
        assertFalse(done.valid());
        assertEquals("当前用户不在待办列表中，无权退回", done.message());
    }

    // ---------- backTypeName / backTypeNameCN ----------

    @Test
    void 退回类型码映射英文码未知回落unknown() {
        assertEquals("to_starter", ProcessRejectRules.backTypeName(1));
        assertEquals("to_prev", ProcessRejectRules.backTypeName(2));
        assertEquals("to_step", ProcessRejectRules.backTypeName(3));
        assertEquals("unknown", ProcessRejectRules.backTypeName(0));
        assertEquals("unknown", ProcessRejectRules.backTypeName(99));
    }

    @Test
    void 退回类型码映射中文名未知回落未知退回() {
        assertEquals("退回发起人", ProcessRejectRules.backTypeNameCN(1));
        assertEquals("退回上一步", ProcessRejectRules.backTypeNameCN(2));
        assertEquals("退回指定步骤", ProcessRejectRules.backTypeNameCN(3));
        assertEquals("未知退回", ProcessRejectRules.backTypeNameCN(0));
        assertEquals("未知退回", ProcessRejectRules.backTypeNameCN(99));
    }

    // ---------- resolveRejectType ----------

    @Test
    void 退回类型null按退回上一步且统一小写() {
        assertEquals("to_prev", ProcessRejectRules.resolveRejectType(null));
        assertEquals("to_step", ProcessRejectRules.resolveRejectType("TO_STEP"));
        assertEquals("to_starter", ProcessRejectRules.resolveRejectType("to_starter"));
    }

    // ---------- rejectLogContent ----------

    @Test
    void 全字段齐备时日志文案逐段拼接() {
        assertEquals("退回：退回上一步，从【部门审批】退至【发起】（目标：张三），意见：不同意",
                ProcessRejectRules.rejectLogContent(result(2, "部门审批", "发起", "张三"), "不同意"));
    }

    @Test
    void 目标步骤名为null时不拼从至段() {
        assertEquals("退回：退回发起人（目标：张三），意见：不同意",
                ProcessRejectRules.rejectLogContent(result(1, "部门审批", null, "张三"), "不同意"));
    }

    @Test
    void 来源步骤名为null时用空串兜底不出现null文本() {
        assertEquals("退回：退回上一步，从【】退至【发起】（目标：张三），意见：不同意",
                ProcessRejectRules.rejectLogContent(result(2, null, "发起", "张三"), "不同意"));
    }

    @Test
    void 目标用户名为null时不拼目标段() {
        assertEquals("退回：退回指定步骤，从【部门审批】退至【发起】，意见：不同意",
                ProcessRejectRules.rejectLogContent(result(3, "部门审批", "发起", null), "不同意"));
    }

    @Test
    void 意见为null或空白时不拼意见段() {
        assertEquals("退回：退回上一步，从【部门审批】退至【发起】（目标：张三）",
                ProcessRejectRules.rejectLogContent(result(2, "部门审批", "发起", "张三"), null));
        assertEquals("退回：退回上一步，从【部门审批】退至【发起】（目标：张三）",
                ProcessRejectRules.rejectLogContent(result(2, "部门审批", "发起", "张三"), "   "));
    }

    @Test
    void 未知退回类型日志用未知退回兜底() {
        assertEquals("退回：未知退回",
                ProcessRejectRules.rejectLogContent(result(0, null, null, null), null));
    }
}