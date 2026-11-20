package org.flowengine.oaproject.task.domain.ct.statemachine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261116-chenweihua：状态机全路径单测（ct 重构 T0-04）
 * 方案镜像 V20261116_34 种子矩阵；重点覆盖旁路封堵与守卫。
 */
@Tag("dev")
class StateMachineTest {

    private StateMachine machine;

    @BeforeEach
    void setUp() {
        StatusScheme scheme = new StatusScheme(1001L);
        scheme.addStatus(new StatusScheme.StatusDef("DRAFT", "草稿", "TODO", null, 1));
        scheme.addStatus(new StatusScheme.StatusDef("TODO", "待开始", "TODO", null, 2));
        scheme.addStatus(new StatusScheme.StatusDef("DOING", "进行中", "DOING", null, 3));
        scheme.addStatus(new StatusScheme.StatusDef("SUBMITTED", "待提交", "DOING", null, 4));
        scheme.addStatus(new StatusScheme.StatusDef("AUDITING", "待验收", "DOING", null, 5));
        scheme.addStatus(new StatusScheme.StatusDef("DONE", "已完成", "DONE", null, 6));
        scheme.addStatus(new StatusScheme.StatusDef("PAUSED", "已暂停", "DOING", null, 7));
        scheme.addStatus(new StatusScheme.StatusDef("CANCELLED", "已取消", "CANCELLED", null, 8));
        scheme.addStatus(new StatusScheme.StatusDef("VOID", "已作废", "CANCELLED", null, 9));
        String[][] plain = {
                {"DRAFT", "TODO"}, {"TODO", "DOING"}, {"DOING", "SUBMITTED"},
                {"SUBMITTED", "AUDITING"}, {"AUDITING", "DOING"},
                {"DOING", "PAUSED"}, {"PAUSED", "DOING"},
                {"DRAFT", "CANCELLED"}, {"TODO", "CANCELLED"}, {"DOING", "CANCELLED"},
        };
        for (String[] p : plain) {
            scheme.addTransition(new StatusScheme.TransitionDef(p[0], p[1], null));
        }
        scheme.addTransition(new StatusScheme.TransitionDef("AUDITING", "DONE", "{\"acceptanceRequired\":true}"));
        for (String from : List.of("DRAFT", "TODO", "DOING", "SUBMITTED", "AUDITING", "PAUSED")) {
            scheme.addTransition(new StatusScheme.TransitionDef(from, "VOID", "{\"roles\":[\"OWNER\",\"PM\",\"SYSTEM\"]}"));
        }
        scheme.addTransition(new StatusScheme.TransitionDef("DONE", "DOING", "{\"roles\":[\"OWNER\",\"PM\",\"SYSTEM\"]}"));
        machine = new StateMachine(scheme);
    }

    private GuardContext member() {
        return GuardContext.of(1L, Set.of("MEMBER"));
    }

    private GuardContext owner() {
        return GuardContext.of(1L, Set.of("OWNER"));
    }

    @Test
    void goldenPathAllowed() {
        assertTrue(machine.canTransit("DRAFT", "TODO", member()).allowed());
        assertTrue(machine.canTransit("TODO", "DOING", member()).allowed());
        assertTrue(machine.canTransit("DOING", "SUBMITTED", member()).allowed());
        assertTrue(machine.canTransit("SUBMITTED", "AUDITING", member()).allowed());
    }

    @Test
    void bypassDraftToDoneDenied() {
        // 旧系统「结项直写 COMPLETED」旁路在此必须被拒绝
        StateMachine.Decision d = machine.canTransit("DRAFT", "DONE", owner());
        assertFalse(d.allowed());
        assertFalse(machine.canTransit("DOING", "DONE", owner()).allowed());
        assertFalse(machine.canTransit("TODO", "DONE", owner()).allowed());
    }

    @Test
    void acceptanceGuardBlocksDoneUntilPassed() {
        GuardContext notPassed = new GuardContext(1L, Set.of("OWNER"), Map.of(), false, false);
        StateMachine.Decision denied = machine.canTransit("AUDITING", "DONE", notPassed);
        assertFalse(denied.allowed());
        assertTrue(denied.violations().get(0).contains("验收"));
        GuardContext passed = new GuardContext(1L, Set.of("OWNER"), Map.of(), true, false);
        assertTrue(machine.canTransit("AUDITING", "DONE", passed).allowed());
    }

    @Test
    void voidRequiresElevatedRole() {
        assertFalse(machine.canTransit("DOING", "VOID", member()).allowed());
        assertTrue(machine.canTransit("DOING", "VOID", owner()).allowed());
    }

    @Test
    void reopenRequiresElevatedRole() {
        assertFalse(machine.canTransit("DONE", "DOING", member()).allowed());
        assertTrue(machine.canTransit("DONE", "DOING", owner()).allowed());
    }

    @Test
    void cancelledIsTerminalNoOutflow() {
        assertFalse(machine.canTransit("CANCELLED", "DOING", owner()).allowed());
        assertFalse(machine.canTransit("VOID", "TODO", owner()).allowed());
    }

    @Test
    void sameStatusAndUnknownStatusDenied() {
        assertFalse(machine.canTransit("DOING", "DOING", member()).allowed());
        assertFalse(machine.canTransit("DOING", "NOT_EXIST", member()).allowed());
        assertFalse(machine.canTransit("NOT_EXIST", "DOING", member()).allowed());
        assertFalse(machine.canTransit(null, "DOING", member()).allowed());
    }

    @Test
    void requiredFieldsGuard() {
        StatusScheme scheme = new StatusScheme(2L);
        scheme.addStatus(new StatusScheme.StatusDef("A", "甲", "TODO", null, 1));
        scheme.addStatus(new StatusScheme.StatusDef("B", "乙", "DOING", null, 2));
        scheme.addTransition(new StatusScheme.TransitionDef("A", "B", "{\"requiredFields\":[\"description\"]}"));
        StateMachine m = new StateMachine(scheme);
        GuardContext empty = GuardContext.of(1L, Set.of("OWNER"));
        assertFalse(m.canTransit("A", "B", empty).allowed());
        GuardContext filled = new GuardContext(1L, Set.of("OWNER"), Map.of("description", "已补充"), false, false);
        assertTrue(m.canTransit("A", "B", filled).allowed());
    }

    @Test
    void progressReviewedGuardForClosing() {
        StatusScheme scheme = new StatusScheme(3L);
        scheme.addStatus(new StatusScheme.StatusDef("A", "甲", "DOING", null, 1));
        scheme.addStatus(new StatusScheme.StatusDef("DONE", "完成", "DONE", null, 2));
        scheme.addTransition(new StatusScheme.TransitionDef("A", "DONE", "{\"progressReviewedRequired\":true}"));
        StateMachine m = new StateMachine(scheme);
        assertFalse(m.canTransit("A", "DONE", GuardContext.of(1L, Set.of("OWNER"))).allowed());
        GuardContext reviewed = new GuardContext(1L, Set.of("OWNER"), Map.of(), false, true);
        assertTrue(m.canTransit("A", "DONE", reviewed).allowed());
    }

    @Test
    void brokenGuardJsonFailsClosed() {
        StatusScheme scheme = new StatusScheme(4L);
        scheme.addStatus(new StatusScheme.StatusDef("A", "甲", "TODO", null, 1));
        scheme.addStatus(new StatusScheme.StatusDef("B", "乙", "DOING", null, 2));
        scheme.addTransition(new StatusScheme.TransitionDef("A", "B", "{broken"));
        StateMachine m = new StateMachine(scheme);
        assertFalse(m.canTransit("A", "B", member()).allowed());
    }

    @Test
    void schemeValidationRejectsTerminalOutflowAndOrphan() {
        List<String> errors = machine.getScheme().validate();
        assertTrue(errors.isEmpty(), "种子方案应合法: " + errors);

        StatusScheme bad = new StatusScheme(5L);
        bad.addStatus(new StatusScheme.StatusDef("A", "甲", "TODO", null, 1));
        bad.addStatus(new StatusScheme.StatusDef("DONE", "完成", "DONE", null, 2));
        bad.addStatus(new StatusScheme.StatusDef("ORPHAN", "孤岛", "DOING", null, 3));
        bad.addTransition(new StatusScheme.TransitionDef("A", "DONE", null));
        bad.addTransition(new StatusScheme.TransitionDef("DONE", "A", null));
        List<String> badErrors = bad.validate();
        assertEquals(2, badErrors.size());
        assertTrue(badErrors.stream().anyMatch(e -> e.contains("终态")));
        assertTrue(badErrors.stream().anyMatch(e -> e.contains("孤岛")));
    }
}