package org.flowengine.system.integration;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.service.PromptSkillActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * D1-12-02 Prompt/Skill 解析 SPI 接线契约：workai 运行时经 PromptResolvePort
 * 调用 system 侧适配器，无发布/解析异常时返回 null 触发安全回落，不伪报解析成功。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class WorkAiPromptResolveAdapterTest {

    @Mock PromptSkillActionPort promptSkillPort;

    @Test
    void resolveShouldDelegateToRuntimeResolveAndMarkResolved() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("code", "workai.chat.system");
        row.put("version", "1.2.0");
        row.put("content", "注册中心提示词");
        row.put("checksum", "checksum-xyz");
        row.put("source", "ACTIVE");
        row.put("traceable", true);
        when(promptSkillPort.resolveForRuntime("000000", "workai.chat.system", "u:7")).thenReturn(row);
        Map<String, Object> out = new WorkAiPromptResolveAdapter(promptSkillPort)
                .resolve("000000", "workai.chat.system", "u:7");
        assertEquals(Boolean.TRUE, out.get("resolved"));
        assertEquals(Boolean.FALSE, out.get("fallback"));
        assertEquals("1.2.0", out.get("version"));
        assertEquals("checksum-xyz", out.get("checksum"));
        assertEquals("注册中心提示词", out.get("content"));
        verify(promptSkillPort).resolveForRuntime("000000", "workai.chat.system", "u:7");
    }

    @Test
    void resolveShouldReturnNullForSafeFallbackWhenNoPublishedVersion() {
        when(promptSkillPort.resolveForRuntime("000000", "workai.chat.system", "u:7")).thenReturn(null);
        assertNull(new WorkAiPromptResolveAdapter(promptSkillPort).resolve("000000", "workai.chat.system", "u:7"));
    }

    @Test
    void resolveShouldReturnNullInsteadOfPropagatingWhenResolveFails() {
        when(promptSkillPort.resolveForRuntime("000000", "workai.chat.system", "u:7"))
                .thenThrow(new ServiceException("[PS_FORBIDDEN] 缺少权限"));
        assertNull(new WorkAiPromptResolveAdapter(promptSkillPort).resolve("000000", "workai.chat.system", "u:7"));
    }

    @Test
    void resolveShouldFallbackWhenAdapterDelegateMissingOrCodeBlank() {
        assertNull(new WorkAiPromptResolveAdapter((PromptSkillActionPort) null)
                .resolve("000000", "workai.chat.system", "u:7"));
        assertNull(new WorkAiPromptResolveAdapter(promptSkillPort).resolve("000000", "  ", "u:7"));
    }
}
