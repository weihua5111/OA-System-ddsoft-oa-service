package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.system.mapper.SysActionDefinitionMapper;
import org.flowengine.system.mapper.SysActionHitlMapper;
import org.flowengine.system.mapper.SysActionInvocationMapper;
import org.flowengine.system.service.ActionExecutorPort;
import org.flowengine.system.service.EventBackboneActionPort;
import org.flowengine.system.service.PolicyKernelActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

/**
 * IM-AI-NATIVE-4.0 严格验收回归（B-03 入参强校验）：
 * 网关 validateInput 必须按 input_schema 校验联合类型（integer|string）、maxLength、
 * maximum/minimum 与 pattern，并在不合法时返回错误（运行期统一映射为 ACTION_INPUT_INVALID 422、零副作用）。
 */
@Tag("dev")
@Tag("local")
class ImActionSchemaValidationTest {

    @SuppressWarnings("unchecked")
    private ActionGatewayActionService service() {
        return new ActionGatewayActionService(
            mock(SysActionDefinitionMapper.class),
            mock(SysActionInvocationMapper.class),
            mock(SysActionHitlMapper.class),
            new ObjectMapper(),
            (ObjectProvider<ActionExecutorPort>) mock(ObjectProvider.class),
            (ObjectProvider<PolicyKernelActionPort>) mock(ObjectProvider.class),
            (ObjectProvider<EventBackboneActionPort>) mock(ObjectProvider.class));
    }

    private static Map<String, Object> manifest(String action) {
        return Map.of(
            "input_schema", "spec/schema/action/" + action + ".input.json",
            "output_schema", "spec/schema/action/" + action + ".output.json");
    }

    @Test
    void maxLengthIsEnforcedForTodoContentAndFaqKeyword() {
        ActionGatewayActionService svc = service();
        // 1000 边界允许；1001 超限必须被拒（零副作用，不进入执行器）
        assertNull(svc.validateInput(manifest("im.todo.persist"),
            Map.of("sessionId", "1_3", "content", "x".repeat(1000))));
        assertNotNull(svc.validateInput(manifest("im.todo.persist"),
            Map.of("sessionId", "1_3", "content", "x".repeat(1001))));
        assertNull(svc.validateInput(manifest("im.faq.list"), Map.of("keyword", "k".repeat(200))));
        assertNotNull(svc.validateInput(manifest("im.faq.list"), Map.of("keyword", "k".repeat(201))));
    }

    @Test
    void wrongTypeIsRejected() {
        ActionGatewayActionService svc = service();
        assertNotNull(svc.validateInput(manifest("im.faq.list"), Map.of("keyword", 12345)));
        assertNotNull(svc.validateInput(manifest("im.unread.aggregate"), Map.of("limit", "10")));
        assertNotNull(svc.validateInput(manifest("im.faq.hit"), Map.of("id", 1.5)));
    }

    @Test
    void unionTypeIdAcceptsIntegerOrNumericStringButRejectsGarbage() {
        ActionGatewayActionService svc = service();
        assertNull(svc.validateInput(manifest("im.faq.hit"), Map.of("id", 123)));
        assertNull(svc.validateInput(manifest("im.faq.hit"), Map.of("id", "123")));
        assertNotNull(svc.validateInput(manifest("im.faq.hit"), Map.of("id", "abc")));
        assertNotNull(svc.validateInput(manifest("im.faq.hit"), Map.of("id", "0")));
        assertNotNull(svc.validateInput(manifest("im.faq.hit"), Map.of("id", 0)));
    }

    @Test
    void numericBoundsAndAdditionalPropertiesAreEnforced() {
        ActionGatewayActionService svc = service();
        assertNull(svc.validateInput(manifest("im.unread.aggregate"), Map.of("limit", 50)));
        assertNotNull(svc.validateInput(manifest("im.unread.aggregate"), Map.of("limit", 51)));
        assertNotNull(svc.validateInput(manifest("im.unread.aggregate"), Map.of("limit", 0)));
        assertNotNull(svc.validateInput(manifest("im.faq.list"), Map.of("evil", "x")));
        // null 可选字段沿用既有宽松语义（跳过校验），不破坏既有调用方
        Map<String, Object> withNull = new java.util.LinkedHashMap<>();
        withNull.put("keyword", null);
        assertNull(svc.validateInput(manifest("im.faq.list"), withNull));
    }
}
