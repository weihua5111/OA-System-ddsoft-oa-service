package org.flowengine.workflow.domain.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 委托场景纯规则行为锁定测试。
 *
 * <p>20261212-chenweihua：规则原在 TaskExecutionService.delegateTask 与
 * BatchDelegateTaskApplicationService。锁住三段校验的先后顺序与逐字文案、
 * 待办比对按租户前缀归一化、实例终态口径（null 放行，3/9/99 拒绝）、
 * 批量上限 50 与转交意见拼接的空值分支。
 */
@Tag("dev")
class TaskDelegationRulesTest {

    // ---------- requireParties ----------

    @Test
    void 操作人为空先于受托人校验且文案逐字一致() {
        for (String bad : new String[]{null, "", "   "}) {
            WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                    () -> TaskDelegationRules.requireParties(bad, null));
            assertEquals("无法识别当前操作人，禁止委托", ex.getMessage());
        }
    }

    @Test
    void 受托人为空拒绝且文案逐字一致() {
        for (String bad : new String[]{null, "", "   "}) {
            WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                    () -> TaskDelegationRules.requireParties("100", bad));
            assertEquals("请选择委托人", ex.getMessage());
        }
    }

    @Test
    void 委托给自己拒绝且文案逐字一致() {
        WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                () -> TaskDelegationRules.requireParties("100", "100"));
        assertEquals("不能委托给自己", ex.getMessage());
    }

    @Test
    void 双方齐备且不同人时通过() {
        assertDoesNotThrow(() -> TaskDelegationRules.requireParties("100", "200"));
    }

    // ---------- containsPendingHandler ----------

    @Test
    void 待办列表为null时判否() {
        assertFalse(TaskDelegationRules.containsPendingHandler(null, "100"));
    }

    @Test
    void 待办行带租户前缀时归一化后仍能匹配() {
        assertTrue(TaskDelegationRules.containsPendingHandler(List.of("1:100"), "100"));
        assertTrue(TaskDelegationRules.containsPendingHandler(Arrays.asList(null, "200"), "200"));
    }

    @Test
    void 不在待办列表时判否() {
        assertFalse(TaskDelegationRules.containsPendingHandler(List.of("100", "200"), "300"));
        assertFalse(TaskDelegationRules.containsPendingHandler(List.of(), "100"));
    }

    // ---------- requireInstanceActive ----------

    @Test
    void 状态为null或非终态时放行() {
        assertDoesNotThrow(() -> TaskDelegationRules.requireInstanceActive(null));
        assertDoesNotThrow(() -> TaskDelegationRules.requireInstanceActive(1));
        assertDoesNotThrow(() -> TaskDelegationRules.requireInstanceActive(2));
        assertDoesNotThrow(() -> TaskDelegationRules.requireInstanceActive(5));
    }

    @Test
    void 已完成已退回已作废拒绝且文案逐字一致() {
        for (int status : new int[]{3, 9, 99}) {
            WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                    () -> TaskDelegationRules.requireInstanceActive(status));
            assertEquals("流程已结束，无法委托", ex.getMessage());
        }
    }

    // ---------- requireBatchSize ----------

    @Test
    void 空批量拒绝且文案逐字一致() {
        WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                () -> TaskDelegationRules.requireBatchSize(0));
        assertEquals("批量转交请求不能为空", ex.getMessage());
    }

    @Test
    void 五十条以内放行() {
        assertDoesNotThrow(() -> TaskDelegationRules.requireBatchSize(1));
        assertDoesNotThrow(() -> TaskDelegationRules.requireBatchSize(50));
    }

    @Test
    void 超过五十条拒绝且文案带上限与实际条数() {
        WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                () -> TaskDelegationRules.requireBatchSize(51));
        assertEquals("单次批量转交最多 50 条，当前 51 条", ex.getMessage());
    }

    // ---------- opinionContent ----------

    @Test
    void 意见原因操作人齐备时逐段拼接() {
        assertEquals("任务转交给: 200，原因: 出差，操作人: 100",
                TaskDelegationRules.opinionContent("200", "出差", "100"));
    }

    @Test
    void 原因为null或空白时不拼原因段() {
        assertEquals("任务转交给: 200，操作人: 100",
                TaskDelegationRules.opinionContent("200", null, "100"));
        assertEquals("任务转交给: 200，操作人: 100",
                TaskDelegationRules.opinionContent("200", "   ", "100"));
    }

    @Test
    void 操作人为null时不拼操作人段() {
        assertEquals("任务转交给: 200",
                TaskDelegationRules.opinionContent("200", null, null));
        assertEquals("任务转交给: 200，原因: 出差",
                TaskDelegationRules.opinionContent("200", "出差", null));
    }
}