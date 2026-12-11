package org.flowengine.workflow.domain.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 监控转交纯规则行为锁定测试。
 *
 * <p>20261212-chenweihua：规则原在 TaskForwardService.transferInstStepUsers。
 * 锁住校验顺序（实例/步骤先于主办人）、逐字文案，以及「主办在前、经办在后、
 * LinkedHashSet 去重保序、null/空白经办剔除」的排序口径。
 */
@Tag("dev")
class TaskTransferRulesTest {

    @Test
    void 实例或步骤为空先于主办人校验且文案逐字一致() {
        for (String bad : new String[]{null, "", "   "}) {
            WorkflowBusinessException ex1 = assertThrows(WorkflowBusinessException.class,
                    () -> TaskTransferRules.resolveHandlers(bad, "s1", null, null));
            assertEquals("流程实例ID或步骤ID为空", ex1.getMessage());
            WorkflowBusinessException ex2 = assertThrows(WorkflowBusinessException.class,
                    () -> TaskTransferRules.resolveHandlers("i1", bad, null, null));
            assertEquals("流程实例ID或步骤ID为空", ex2.getMessage());
        }
    }

    @Test
    void 主办人为空拒绝且文案逐字一致() {
        for (String bad : new String[]{null, "", "   "}) {
            WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                    () -> TaskTransferRules.resolveHandlers("i1", "s1", bad, List.of("u1")));
            assertEquals("主办人不能为空", ex.getMessage());
        }
    }

    @Test
    void 主办恒在首位且经办按传入顺序去重() {
        assertEquals(List.of("host", "u1", "u2"),
                List.copyOf(TaskTransferRules.resolveHandlers("i1", "s1", "host",
                        List.of("u1", "u2", "u1"))));
    }

    @Test
    void 主办同时被选为经办时只保留主办身份() {
        assertEquals(List.of("host", "u1"),
                List.copyOf(TaskTransferRules.resolveHandlers("i1", "s1", "host",
                        List.of("host", "u1"))));
    }

    @Test
    void null与空白经办被剔除() {
        assertEquals(List.of("host", "u1"),
                List.copyOf(TaskTransferRules.resolveHandlers("i1", "s1", "host",
                        Arrays.asList(null, "", "   ", "u1"))));
    }

    @Test
    void 经办列表为null时只含主办() {
        assertEquals(List.of("host"),
                List.copyOf(TaskTransferRules.resolveHandlers("i1", "s1", "host", null)));
    }
}