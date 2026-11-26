package org.flowengine.pm.domain.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.config.PmConfigModel;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 工作流校验单测（20261127-chenweihua）
 */
@Tag("dev")
class WorkflowValidatorTest {

    private final WorkflowValidator validator = new WorkflowValidator();

    private PmConfigModel config() {
        PmConfigModel c = new PmConfigModel();
        PmConfigModel.Workflow wf = new PmConfigModel.Workflow();
        PmConfigModel.Status todo = new PmConfigModel.Status();
        todo.setKey("todo");
        todo.setName("待处理");
        todo.setCategory("todo");
        todo.setSort(1);
        PmConfigModel.Status doing = new PmConfigModel.Status();
        doing.setKey("doing");
        doing.setName("进行中");
        doing.setCategory("doing");
        doing.setSort(2);
        PmConfigModel.Status done = new PmConfigModel.Status();
        done.setKey("done");
        done.setName("已完成");
        done.setCategory("done");
        done.setSort(3);
        wf.setStatuses(List.of(todo, doing, done));
        PmConfigModel.Transition t1 = new PmConfigModel.Transition();
        t1.setFrom("todo");
        t1.setTo("doing");
        t1.setRoles(List.of("owner", "admin", "member"));
        PmConfigModel.Transition t2 = new PmConfigModel.Transition();
        t2.setFrom("doing");
        t2.setTo("done");
        t2.setRoles(List.of("owner", "admin", "member"));
        t2.setRequired(List.of("resolution"));
        wf.setTransitions(List.of(t1, t2));
        c.setWorkflow(Map.of("task", wf));
        return c;
    }

    @Test
    void validTransition() {
        var target = validator.validateTransition(config(), "task", "todo", "doing", "member", Map.of());
        assertEquals("doing", target.getCategory());
    }

    @Test
    void illegalTransitionRejected() {
        assertThrows(ServiceException.class,
                () -> validator.validateTransition(config(), "task", "todo", "done", "member", Map.of()));
    }

    @Test
    void roleInsufficientRejected() {
        assertThrows(ServiceException.class,
                () -> validator.validateTransition(config(), "task", "todo", "doing", "guest", Map.of()));
    }

    @Test
    void requiredFieldEnforced() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> validator.validateTransition(config(), "task", "doing", "done", "member", Map.of()));
        assertTrue(ex.getMessage().contains("resolution"));
        var ok = validator.validateTransition(config(), "task", "doing", "done", "member", Map.of("resolution", "fixed"));
        assertEquals("done", ok.getCategory());
    }

    @Test
    void initialStatusIsFirstTodo() {
        assertEquals("todo", validator.initialStatus(config(), "task").getKey());
    }

    @Test
    void unknownItemTypeRejected() {
        assertThrows(ServiceException.class, () -> validator.initialStatus(config(), "bug"));
    }

    @Test
    void categoryOf() {
        assertEquals("doing", validator.categoryOf(config(), "task", "doing"));
    }
}