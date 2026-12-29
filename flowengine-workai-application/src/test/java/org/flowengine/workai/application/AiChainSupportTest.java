package org.flowengine.workai.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.application.support.AiChainSupport;
import org.flowengine.workai.application.support.AiRunFailure;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * PLAN §1.1 链式占位符解析与计划静态校验纯单测（0 网络）：
 * 整体替换保留原类型、嵌入标量插值、数组下标 .0/[0]、缺失/对象插值失败、前向/自引用/环引用拒绝。
 */
@Tag("local")
class AiChainSupportTest {

    private static Map<String, Object> todoResult() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("taskId", "T-1");
        row.put("instId", "PI-1");
        row.put("taskName", "请假审批");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("count", 1);
        data.put("todos", List.of(row));
        return data;
    }

    @Test
    void wholePlaceholderReplacesWithOriginalTypedValue() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("instId", "{{steps.s1.todos.0.instId}}");
        Map<String, Object> results = Map.of("s1", todoResult());

        AiChainSupport.ResolveResult rr = AiChainSupport.resolveArgs(args, results, "s2");
        assertEquals("PI-1", rr.args().get("instId"));
        assertEquals(1, rr.resolved().size());
        assertEquals("s1", rr.resolved().get(0).stepId());
        assertEquals("todos.0.instId", rr.resolved().get(0).path());
        // 入参不被修改
        assertEquals("{{steps.s1.todos.0.instId}}", args.get("instId"));
    }

    @Test
    void embeddedStringInterpolatesScalarsAndSupportsBracketIndex() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("label", "任务={{steps.s1.todos[0].taskId}}/实例={{steps.s1.todos.0.instId}}");
        Map<String, Object> results = Map.of("s1", todoResult());

        AiChainSupport.ResolveResult rr = AiChainSupport.resolveArgs(args, results, "s2");
        assertEquals("任务=T-1/实例=PI-1", rr.args().get("label"));
        assertEquals(2, rr.resolved().size());
    }

    @Test
    void nestedMapAndListAreTraversed() {
        Map<String, Object> formData = new LinkedHashMap<>();
        formData.put("instanceId", "{{steps.s1.todos.0.instId}}");
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("formData", formData);
        args.put("tags", List.of("{{steps.s1.todos.0.taskId}}", "fixed"));
        Map<String, Object> results = Map.of("s1", todoResult());

        AiChainSupport.ResolveResult rr = AiChainSupport.resolveArgs(args, results, "s3");
        @SuppressWarnings("unchecked")
        Map<String, Object> resolvedForm = (Map<String, Object>) rr.args().get("formData");
        assertEquals("PI-1", resolvedForm.get("instanceId"));
        @SuppressWarnings("unchecked")
        List<Object> tags = (List<Object>) rr.args().get("tags");
        assertEquals("T-1", tags.get(0));
        assertEquals("fixed", tags.get(1));
    }

    @Test
    void wrapperAndDataPrefixConventionsAreAccepted() {
        // state 存放 tool.completed.result 包装对象（含 data），且占位符显式带 data. 前缀
        Map<String, Object> wrapper = new LinkedHashMap<>();
        wrapper.put("data", todoResult());
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("taskId", "{{steps.s1.data.todos[0].taskId}}");
        AiChainSupport.ResolveResult rr = AiChainSupport.resolveArgs(args, Map.of("s1", wrapper), "s4");
        assertEquals("T-1", rr.args().get("taskId"));
    }

    @Test
    void dataPrefixBracketPathResolvesAgainstPayloadRoot() {
        // 与 E 参考链登记口径一致：{{steps.s1.data.todos[0].taskId}}，而 state.stepResults.s1 存的是 payload 根
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("taskId", "{{steps.s1.data.todos[0].taskId}}");
        AiChainSupport.ResolveResult rr = AiChainSupport.resolveArgs(args, Map.of("s1", todoResult()), "s4");
        assertEquals("T-1", rr.args().get("taskId"));
    }

    @Test
    void missingPathFailsWithCodeStepIdAndRawPlaceholder() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("instId", "{{steps.s1.todos.0.notExist}}");
        AiRunFailure f = assertThrows(AiRunFailure.class,
                () -> AiChainSupport.resolveArgs(args, Map.of("s1", todoResult()), "s2"));
        assertEquals("AI_CHAIN_INPUT_UNRESOLVED", f.code());
        assertEquals(422, f.httpCode());
        assertTrue(f.getMessage().contains("s2"), f.getMessage());
        assertTrue(f.getMessage().contains("{{steps.s1.todos.0.notExist}}"), f.getMessage());
        assertTrue(f.getMessage().contains("s1"), f.getMessage());
    }

    @Test
    void missingPriorStepResultFails() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("taskId", "{{steps.s1.todos.0.taskId}}");
        AiRunFailure f = assertThrows(AiRunFailure.class,
                () -> AiChainSupport.resolveArgs(args, Map.of(), "s4"));
        assertEquals("AI_CHAIN_INPUT_UNRESOLVED", f.code());
        assertTrue(f.getMessage().contains("s1"));
    }

    @Test
    void objectEmbeddedInStringIsUnresolved() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("note", "rows={{steps.s1.todos}}");
        AiRunFailure f = assertThrows(AiRunFailure.class,
                () -> AiChainSupport.resolveArgs(args, Map.of("s1", todoResult()), "s3"));
        assertEquals("AI_CHAIN_INPUT_UNRESOLVED", f.code());
        assertTrue(f.getMessage().contains("对象/数组"), f.getMessage());
    }

    @Test
    void nullValueAtPathIsUnresolved() {
        Map<String, Object> data = new LinkedHashMap<>();
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("taskId", "T-1");
        row.put("instId", null);
        data.put("todos", List.of(row));
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("instId", "{{steps.s1.todos.0.instId}}");
        AiRunFailure f = assertThrows(AiRunFailure.class,
                () -> AiChainSupport.resolveArgs(args, Map.of("s1", data), "s2"));
        assertEquals("AI_CHAIN_INPUT_UNRESOLVED", f.code());
    }

    @Test
    void validOrderedChainPassesValidation() {
        List<Map<String, Object>> plan = List.of(
                step("s1", "workflow.todo.list", Map.of("limit", 5), null),
                step("s2", "workflow.inst.detail",
                        Map.of("instId", "{{steps.s1.todos.0.instId}}"), List.of("s1")),
                step("s3", "workflow.precheck",
                        Map.of("formData", Map.of("instanceId", "{{steps.s1.todos.0.instId}}")),
                        List.of("s1", "s2")),
                step("s4", "workflow.task.brief",
                        Map.of("taskId", "{{steps.s1.todos.0.taskId}}"), List.of("s1")));
        AiChainSupport.validatePlan(plan); // 不抛异常即通过
    }

    @Test
    void forwardReferenceInArgsRejected() {
        List<Map<String, Object>> plan = List.of(
                step("s1", "workflow.inst.detail",
                        Map.of("instId", "{{steps.s2.instance.instId}}"), null),
                step("s2", "workflow.task.brief", Map.of("taskId", "T-1"), null));
        AiRunFailure f = assertThrows(AiRunFailure.class, () -> AiChainSupport.validatePlan(plan));
        assertEquals("AI_PLAN_INVALID", f.code());
        assertEquals(422, f.httpCode());
        assertTrue(f.getMessage().contains("前向引用"), f.getMessage());
    }

    @Test
    void forwardDependencyRejected() {
        List<Map<String, Object>> plan = List.of(
                step("s1", "workflow.todo.list", Map.of(), List.of("s2")),
                step("s2", "workflow.task.brief", Map.of("taskId", "T-1"), null));
        AiRunFailure f = assertThrows(AiRunFailure.class, () -> AiChainSupport.validatePlan(plan));
        assertEquals("AI_PLAN_INVALID", f.code());
        assertTrue(f.getMessage().contains("前向"), f.getMessage());
    }

    @Test
    void selfReferenceRejected() {
        List<Map<String, Object>> plan = List.of(
                step("s1", "workflow.todo.list", Map.of(), List.of("s1")));
        AiRunFailure f = assertThrows(AiRunFailure.class, () -> AiChainSupport.validatePlan(plan));
        assertEquals("AI_PLAN_INVALID", f.code());
        assertTrue(f.getMessage().contains("自引用"), f.getMessage());

        List<Map<String, Object>> selfArg = List.of(
                step("s1", "workflow.todo.list", Map.of("x", "{{steps.s1.todos}}"), null));
        AiRunFailure f2 = assertThrows(AiRunFailure.class, () -> AiChainSupport.validatePlan(selfArg));
        assertEquals("AI_PLAN_INVALID", f2.code());
    }

    @Test
    void cycleDependencyRejected() {
        // s1→s2 与 s2→s1 构成环；按顺序校验时 s1 对 s2 的依赖即前向引用，必须拒绝
        List<Map<String, Object>> plan = List.of(
                step("s1", "workflow.todo.list", Map.of(), List.of("s2")),
                step("s2", "workflow.task.brief", Map.of("taskId", "T-1"), List.of("s1")));
        AiRunFailure f = assertThrows(AiRunFailure.class, () -> AiChainSupport.validatePlan(plan));
        assertEquals("AI_PLAN_INVALID", f.code());
    }

    @Test
    void unknownDependencyAndDuplicateStepIdRejected() {
        List<Map<String, Object>> unknown = List.of(
                step("s1", "workflow.todo.list", Map.of(), List.of("nope")));
        AiRunFailure f = assertThrows(AiRunFailure.class, () -> AiChainSupport.validatePlan(unknown));
        assertEquals("AI_PLAN_INVALID", f.code());
        assertTrue(f.getMessage().contains("不存在"));

        List<Map<String, Object>> dup = List.of(
                step("s1", "workflow.todo.list", Map.of(), null),
                step("s1", "workflow.task.brief", Map.of("taskId", "T-1"), null));
        AiRunFailure f2 = assertThrows(AiRunFailure.class, () -> AiChainSupport.validatePlan(dup));
        assertEquals("AI_PLAN_INVALID", f2.code());
        assertTrue(f2.getMessage().contains("重复"));
    }

    private static Map<String, Object> step(String id, String cap, Map<String, Object> args,
                                            List<String> dependsOn) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("stepId", id);
        s.put("capabilityId", cap);
        s.put("args", args);
        if (dependsOn != null) {
            s.put("dependsOn", dependsOn);
        }
        return s;
    }
}
