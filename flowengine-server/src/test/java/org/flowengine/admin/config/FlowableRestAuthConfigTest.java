package org.flowengine.admin.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Flowable REST 认证过滤器 P0-01 回归测试。
 *
 * <p>覆盖「匿名一律 401」「token 解析」「部署写操作判定」三条关键边界，
 * 避免再次出现「只做 checkLogin、子 servlet 读不到上下文、权限缺口被 fail-closed 掩盖」。
 */
@Tag("dev")
@Tag("local")
class FlowableRestAuthConfigTest {

    @Test
    void resolveToken_should_strip_bearer_prefix() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer test-token-123");

        assertEquals("test-token-123", FlowableRestAuthConfig.resolveToken(request));
    }

    @Test
    void resolveToken_should_return_null_when_header_missing_or_blank() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        assertNull(FlowableRestAuthConfig.resolveToken(request));

        request.addHeader("Authorization", "   ");
        assertNull(FlowableRestAuthConfig.resolveToken(request));
    }

    @Test
    void isDefinitionWrite_should_only_cover_definition_repository_writes() {
        assertTrue(FlowableRestAuthConfig.isDefinitionWrite(
                "/process-api/repository/deployments", "POST"));
        assertTrue(FlowableRestAuthConfig.isDefinitionWrite(
                "/dmn-api/repository/deployments", "POST"));
        assertTrue(FlowableRestAuthConfig.isDefinitionWrite(
                "/cmmn-api/repository/models", "PUT"));

        assertFalse(FlowableRestAuthConfig.isDefinitionWrite(
                "/process-api/repository/deployments", "GET"));
        assertFalse(FlowableRestAuthConfig.isDefinitionWrite(
                "/process-api/runtime/process-instances", "POST"));
        assertFalse(FlowableRestAuthConfig.isDefinitionWrite(
                "/process-api/repository/deployments", "OPTIONS"));
    }

    @Test
    void anonymous_request_should_be_rejected_without_calling_chain() throws IOException, jakarta.servlet.ServletException {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/process-api/repository/deployments");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        new FlowableRestAuthConfig.FlowableRestAuthFilter().doFilter(request, response, chain);

        assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
        verify(chain, never()).doFilter(request, response);
    }
}
