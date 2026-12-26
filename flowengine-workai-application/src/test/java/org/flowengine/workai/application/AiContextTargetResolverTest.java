package org.flowengine.workai.application;

import org.flowengine.workai.application.service.AiContextTargetResolver;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Ontology 对象定位器：从真实 spec/mapping + spec/ontology 解析 objectType/objectId。 */
@Tag("local")
class AiContextTargetResolverTest {

    private final AiContextTargetResolver resolver = new AiContextTargetResolver();

    @Test
    void resolvesTaskCompleteToCollabTaskByTaskId() {
        AiContextTargetResolver.Target target = resolver.resolve("task.complete", Map.of("taskId", "42"));
        assertEquals("CollabTask", target.objectType());
        assertEquals(42L, target.objectId());
    }

    @Test
    void resolvesWhenIdKeyIsPrimaryKey() {
        AiContextTargetResolver.Target target = resolver.resolve("collab.task.complete", Map.of("id", 99L));
        assertEquals("CollabTask", target.objectType());
        assertEquals(99L, target.objectId());
    }

    @Test
    void returnsNullForCreateOrUnknownCapability() {
        assertNull(resolver.resolve("task.create", Map.of("title", "新建任务")));
        assertNull(resolver.resolve("unknown.capability", Map.of("id", "1")));
    }
}
