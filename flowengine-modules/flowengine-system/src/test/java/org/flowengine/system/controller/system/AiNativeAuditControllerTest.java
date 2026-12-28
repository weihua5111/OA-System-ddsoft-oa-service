package org.flowengine.system.controller.system;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.mock.SaRequestForMock;
import cn.dev33.satoken.context.mock.SaTokenContextMockUtil;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.common.web.handler.GlobalExceptionHandler;
import org.flowengine.system.mapper.D3AuditTrailMapper;
import org.flowengine.system.service.impl.D3AuditTrailService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * D-07 / D-03 管理端点安全证据：GET /workai/admin/ai-native/audit/{traceId}
 * 1) 真实 Sa-Token SaInterceptor（默认 isAnnotation=true）+ 真实 AiNativeAuditController +
 *    GlobalExceptionHandler：未登录 → HTTP 401，无 system:config:list 权限 → HTTP 403；
 * 2) 有权限 → HTTP 200，且真实 D3AuditTrailService.traceChain 返回的 detail/chain 行中
 *    password/token/phone 等敏感键被脱敏为 ***（不泄漏明文）；
 * 3) 报告写入 evidence/D3-RUNTIME/raw/D3-01-04-audit-security.json（D3_WF_REPORT_DIR）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class AiNativeAuditControllerTest {

    private static final ObjectMapper OM = new ObjectMapper();
    private static final String TENANT = "000000";
    private static final String TRACE_ID = "TRACE-AUDIT-SECURITY-1";

    @Mock
    D3AuditTrailMapper mapper;

    private D3AuditTrailService service;
    private StpInterface originalStpInterface;

    @BeforeEach
    void setUp() {
        originalStpInterface = SaManager.getStpInterface();
        service = new D3AuditTrailService(mapper, OM);
    }

    @AfterEach
    void tearDown() {
        if (originalStpInterface != null) {
            SaManager.setStpInterface(originalStpInterface);
        }
        SaTokenContextMockUtil.clearContext();
    }

    private static MockMvc mockMvc(D3AuditTrailService svc) {
        // 默认构造器 SaInterceptor.isAnnotation=true：真实执行方法上的 @SaCheckPermission 注解校验
        return MockMvcBuilders.standaloneSetup(new AiNativeAuditController(svc))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addInterceptors(new cn.dev33.satoken.interceptor.SaInterceptor())
                .build();
    }

    private static void setStpPermission(List<String> permissions) {
        SaManager.setStpInterface(new StpInterface() {
            @Override
            public List<String> getPermissionList(Object loginId, String loginType) {
                return permissions;
            }

            @Override
            public List<String> getRoleList(Object loginId, String loginType) {
                return List.of();
            }
        });
    }

    /** 在 Mock 上下文中登录并返回可用的 Authorization 头值。 */
    private static String loginAndHeader(long userId) {
        return SaTokenContextMockUtil.setMockContext(() -> {
            StpUtil.login(userId);
            String token = StpUtil.getTokenValue();
            String prefix = SaManager.getConfig().getTokenPrefix();
            String tokenName = SaManager.getConfig().getTokenName();
            String headerValue = (prefix == null || prefix.isBlank()) ? token : prefix + " " + token;
            SaRequestForMock request = (SaRequestForMock) SaHolder.getRequest();
            request.headerMap.put(tokenName, headerValue);
            return headerValue;
        });
    }

    private static int perform(MockMvc mvc, String headerValue, MvcResult[] holder) throws Exception {
        int[] status = new int[1];
        SaTokenContextMockUtil.setMockContext(() -> {
            try {
                SaRequestForMock request = (SaRequestForMock) SaHolder.getRequest();
                if (headerValue != null) {
                    request.headerMap.put(SaManager.getConfig().getTokenName(), headerValue);
                }
                MvcResult result = mvc.perform(get("/workai/admin/ai-native/audit/{traceId}", TRACE_ID))
                        .andReturn();
                holder[0] = result;
                status[0] = result.getResponse().getStatus();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        return status[0];
    }

    @Test
    void auditEndpointRequiresLogin401AndPermissionAnnotation() throws Exception {
        Method method = AiNativeAuditController.class.getDeclaredMethod("audit", String.class);
        SaCheckPermission annotation = method.getAnnotation(SaCheckPermission.class);
        assertNotNull(annotation, "audit 必须声明 @SaCheckPermission");
        assertEquals("system:config:list", annotation.value()[0]);

        MockMvc mvc = mockMvc(service);
        MvcResult[] result = new MvcResult[1];
        int status = perform(mvc, null, result);
        assertEquals(401, status, "未登录访问审计管理端点必须 401");
        assertTrue(result[0].getResponse().getContentAsString(StandardCharsets.UTF_8).contains("401"),
                "401 响应体应包含认证失败语义");
        verify(mapper, never()).selectOperationLogsByTrace(anyString(), anyString());
        writeReport("D3-01-04-audit-security", Map.of(
                "unauthorizedHttpStatus", status,
                "permissionAnnotation", annotation.value()[0],
                "interceptor", "cn.dev33.satoken.interceptor.SaInterceptor(isAnnotation=true)"));
    }

    @Test
    void auditEndpointRejectsLoggedInWithoutPermission403() throws Exception {
        setStpPermission(List.of("workflow:task:query"));
        String header = loginAndHeader(910001L);

        MockMvc mvc = mockMvc(service);
        MvcResult[] result = new MvcResult[1];
        int status = perform(mvc, header, result);
        assertEquals(403, status, "已登录但缺 system:config:list 权限必须 403");
        assertTrue(result[0].getResponse().getContentAsString(StandardCharsets.UTF_8).contains("403"),
                "403 响应体应包含权限不足语义");
        verify(mapper, never()).selectOperationLogsByTrace(anyString(), anyString());
        writeReport("D3-01-04-audit-security", Map.of(
                "forbiddenHttpStatus", status,
                "forbiddenWithoutPermission", true,
                "permissionAnnotation", "system:config:list"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void auditEndpointReturnsMaskedChainForAuthorizedCaller() throws Exception {
        setStpPermission(List.of("system:config:list"));
        String header = loginAndHeader(910002L);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("auditId", "audit-sec-1");
        detail.put("traceId", TRACE_ID);
        detail.put("action", "workflow.instance.start");
        detail.put("outcome", "SUCCESS");
        detail.put("password", "PlainPassw0rd!");
        detail.put("phone", "13800000000");
        detail.put("idCard", "110101199001011234");
        detail.put("input", Map.of("token", "tok-plain-123", "title", "报销申请"));
        detail.put("feAiAuditLogId", 1798425640207047L);
        Map<String, Object> auditRow = new LinkedHashMap<>();
        auditRow.put("id", "audit-sec-1");
        auditRow.put("module", "AI-NATIVE");
        auditRow.put("action", "workflow.instance.start");
        auditRow.put("biz_code", TRACE_ID);
        auditRow.put("summary", "workflow.instance.start|SUCCESS");
        auditRow.put("detail_json", OM.writeValueAsString(detail));

        Map<String, Object> runRow = new LinkedHashMap<>();
        runRow.put("id", 1L);
        runRow.put("status", "completed");
        runRow.put("input_text", "{\"phone\":\"13900000000\",\"title\":\"请假\"}");
        Map<String, Object> stepRow = new LinkedHashMap<>();
        stepRow.put("id", 2L);
        stepRow.put("params_json", "{\"secret\":\"sec-plain\",\"name\":\"审批\"}");

        when(mapper.selectOperationLogsByTrace(TENANT, TRACE_ID)).thenReturn(List.of(auditRow));
        when(mapper.selectRunsByTrace(TENANT, TRACE_ID)).thenReturn(List.of(runRow));
        when(mapper.selectStepsByTrace(TENANT, TRACE_ID)).thenReturn(List.of(stepRow));
        when(mapper.selectApprovalsByTrace(TENANT, TRACE_ID)).thenReturn(List.of());
        when(mapper.selectInvocationsByTrace(TENANT, TRACE_ID)).thenReturn(List.of());
        when(mapper.selectOutboxByTrace(TENANT, TRACE_ID)).thenReturn(List.of());
        when(mapper.selectFeAuditLogsByIds(anyString(), anyList())).thenReturn(List.of());

        MockMvc mvc = mockMvc(service);
        MvcResult[] result = new MvcResult[1];
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
            int status = perform(mvc, header, result);
            assertEquals(200, status, "有 system:config:list 权限应 200");
            String body = result[0].getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertTrue(body.contains("audit-sec-1"), "应返回审计记录");
            assertTrue(body.contains("***"), "敏感字段应脱敏为 ***");
            for (String plain : List.of("PlainPassw0rd!", "13800000000", "110101199001011234", "tok-plain-123",
                    "13900000000", "sec-plain")) {
                assertFalse(body.contains(plain), "响应不得包含明文敏感值: " + plain);
            }
            Map<String, Object> parsed = OM.readValue(body, Map.class);
            Map<String, Object> data = (Map<String, Object>) parsed.get("data");
            Map<String, Object> chain = (Map<String, Object>) data.get("chain");
            assertTrue(((List<?>) chain.get("runs")).size() == 1, "chain.runs 应保留");
            Map<String, Object> run = (Map<String, Object>) ((List<?>) chain.get("runs")).get(0);
            String maskedRunText = String.valueOf(run.get("input_text"));
            assertTrue(maskedRunText.contains("***"), "JSON 字符串字段应解析并脱敏: " + maskedRunText);
            assertFalse(maskedRunText.contains("13900000000"));
            writeReport("D3-01-04-audit-security", Map.of(
                    "authorizedHttpStatus", status,
                    "maskedResponse", true,
                    "sensitivePlaintextAbsent", true,
                    "permissionAnnotation", "system:config:list",
                    "interceptor", "cn.dev33.satoken.interceptor.SaInterceptor(isAnnotation=true)"));
        }
    }

    private static void writeReport(String name, Map<String, Object> data) {
        String dir = System.getenv("D3_WF_REPORT_DIR");
        if (dir == null || dir.isBlank()) {
            return;
        }
        try {
            Path target = Paths.get(dir);
            Files.createDirectories(target);
            Path file = target.resolve(name + ".json");
            Map<String, Object> body = new LinkedHashMap<>();
            // 合并同一测试类多个用例写入的字段（401/403/200 证据合并为一份 raw）
            if (Files.isRegularFile(file)) {
                try {
                    Map<?, ?> existing = OM.readValue(Files.readString(file, StandardCharsets.UTF_8), Map.class);
                    existing.forEach((k, v) -> body.put(String.valueOf(k), v));
                } catch (Exception ignore) {
                    // 旧文件不可读时重新写入
                }
            }
            body.put("test", name);
            body.putAll(data);
            body.put("recordedAt", LocalDateTime.now().toString());
            Files.writeString(file, OM.writerWithDefaultPrettyPrinter().writeValueAsString(body),
                    StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("write report failed: " + e.getMessage(), e);
        }
    }
}
