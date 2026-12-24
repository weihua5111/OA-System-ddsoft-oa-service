package org.flowengine.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.web.handler.GlobalExceptionHandler;
import org.flowengine.system.controller.system.*;
import org.flowengine.system.service.*;
import org.flowengine.system.service.impl.*;
import org.springframework.transaction.annotation.Transactional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** D1 控制器 MockMvc 硬化：HTTP 路由、JSON 契约、委托调用与写端点权限注解全覆盖。 */
@Tag("dev")
@Tag("local")
class D1ControllerMockMvcTest {

    @Test
    void evalOpsControllerShouldBindJsonDelegateAndReturnOkEnvelope() throws Exception {
        EvalOpsActionPort port = mock(EvalOpsActionPort.class);
        when(port.registerSuite(any())).thenReturn(Map.of("code", "suite-1", "cases", 2));
        when(port.ciGate("MODEL", "1.0.0")).thenReturn(Map.of("allowed", true, "runId", 5));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new EvalOpsController(port)).build();
        mvc.perform(post("/evalops/suites").contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"suite-1\",\"targetType\":\"MODEL\",\"cases\":[]}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data.code").value("suite-1"));
        mvc.perform(get("/evalops/gate").param("targetType", "MODEL").param("targetVersion", "1.0.0"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.allowed").value(true));
        verify(port).ciGate("MODEL", "1.0.0");
    }

    @Test
    void uiSchemaControllerShouldBindSchemaShareAndPathVariables() throws Exception {
        UiSchemaActionPort port = mock(UiSchemaActionPort.class);
        when(port.validateSchema(any())).thenReturn(Map.of("valid", true));
        when(port.share(eq(3L), any(), any())).thenReturn(Map.of("shareToken", "uiv_abc"));
        when(port.resolveShared("uiv_abc")).thenReturn(Map.of("name", "视图"));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new UiSchemaController(port)).build();
        mvc.perform(post("/ui-schema/validate").contentType(MediaType.APPLICATION_JSON)
                .content("{\"component\":\"page\",\"children\":[]}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.valid").value(true));
        mvc.perform(post("/ui-schema/views/3/share").contentType(MediaType.APPLICATION_JSON)
                .content("{\"acl\":{\"public\":false},\"expiresAt\":\"2027-01-01T00:00:00\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.shareToken").value("uiv_abc"));
        mvc.perform(get("/ui-schema/shared/uiv_abc")).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.name").value("视图"));
        verify(port).share(eq(3L), argThat(a -> Boolean.FALSE.equals(a.get("public"))), argThat(e -> e != null && e.getYear() == 2027));
    }

    @Test
    void compatAndPromptControllersShouldExposeKernelRoutes() throws Exception {
        AiCompatActionPort compatPort = mock(AiCompatActionPort.class);
        when(compatPort.routeLegacy("knowledge", "c-1")).thenReturn(Map.of("delegate", "kernel", "kernelEndpoint", "/knowledge/docs"));
        MockMvc compat = MockMvcBuilders.standaloneSetup(new AiCompatController(compatPort)).build();
        compat.perform(post("/ai-compat/route").contentType(MediaType.APPLICATION_JSON)
                .content("{\"feature\":\"knowledge\",\"correlationId\":\"c-1\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.kernelEndpoint").value("/knowledge/docs"));
        PromptSkillActionPort ps = mock(PromptSkillActionPort.class);
        when(ps.approve("p1", "1.1.0")).thenReturn(Map.of("status", "GRAY", "trafficPercent", 10));
        MockMvc prompt = MockMvcBuilders.standaloneSetup(new PromptSkillController(ps)).build();
        prompt.perform(post("/prompt-skills/p1/1.1.0/approve"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.trafficPercent").value(10));
        verify(ps).approve("p1", "1.1.0");
    }

    @Test
    void validationAndExceptionMappingShouldUseGlobalAdviceContract() throws Exception {
        EvalOpsActionPort port = mock(EvalOpsActionPort.class);
        when(port.registerSuite(any())).thenThrow(new ServiceException("[EVAL_CASES_REQUIRED]"));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new EvalOpsController(port))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
        // 非法 JSON -> 统一 400 业务码
        mvc.perform(post("/evalops/suites").contentType(MediaType.APPLICATION_JSON).content("{bad-json"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(400));
        // 路径参数类型错误 -> 统一 400
        mvc.perform(get("/evalops/releases/not-a-number/route"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(400));
        // 方法不支持 -> 405
        mvc.perform(post("/evalops/gate")).andExpect(status().isOk()).andExpect(jsonPath("$.code").value(405));
        // 业务 ServiceException -> 统一失败响应，保留业务错误码前缀，不泄露堆栈
        mvc.perform(post("/evalops/suites").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(500))
            .andExpect(jsonPath("$.msg").value(org.hamcrest.Matchers.containsString("EVAL_CASES_REQUIRED")));
    }

    @Test
    void everyD1ServiceMustHaveTransactionalBoundary() {
        List<Class<?>> services = List.of(OntologyRegistryActionService.class, ContextEnvelopeActionService.class,
            ActionGatewayActionService.class, EventBackboneActionService.class, PolicyKernelActionService.class,
            AgentOsActionService.class, AgentMeshActionService.class, DigitalEmployeeActionService.class,
            MemoryFabricActionService.class, KnowledgeActionService.class, ModelGatewayActionService.class,
            PromptSkillActionService.class, AiCompatActionService.class, UiSchemaActionService.class, EvalOpsActionService.class);
        for (Class<?> c : services) {
            Transactional tx = c.getAnnotation(Transactional.class);
            assertTrue(tx != null && tx.rollbackFor().length > 0,
                c.getSimpleName() + " 缺少类级 @Transactional(rollbackFor=Exception.class) 事务边界");
        }
    }

    @Test
    void everyD1WriteEndpointMustDeclareSaCheckPermission() {
        List<Class<?>> controllers = List.of(OntologyRegistryController.class, ContextEnvelopeController.class,
            ActionGatewayController.class, EventBackboneController.class, PolicyKernelController.class,
            AgentOsController.class, AgentMeshController.class, DigitalEmployeeController.class,
            MemoryFabricController.class, KnowledgeRagController.class, ModelGatewayController.class,
            PromptSkillController.class, AiCompatController.class, UiSchemaController.class, EvalOpsController.class);
        int checked = 0;
        for (Class<?> c : controllers) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.isAnnotationPresent(PostMapping.class) || m.isAnnotationPresent(PutMapping.class)
                    || m.isAnnotationPresent(DeleteMapping.class) || m.isAnnotationPresent(PatchMapping.class)) {
                    checked++;
                    assertTrue(m.isAnnotationPresent(SaCheckPermission.class),
                        c.getSimpleName() + "." + m.getName() + " 缺少 @SaCheckPermission");
                }
            }
        }
        assertTrue(checked >= 60, "D1 write endpoints unexpectedly few: " + checked);
    }
}