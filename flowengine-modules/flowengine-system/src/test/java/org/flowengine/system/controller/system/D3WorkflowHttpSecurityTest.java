package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.web.handler.GlobalExceptionHandler;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * B-04 / B-07 HTTP 安全与状态码证据：
 * 1) 对运行中的后端实例做真实未登录请求探测 → 401（默认 8083，可用 D3_LIVE_BASE 指向隔离验证端口如 8084）；
 * 2) 真实 D3WorkflowInstanceGovernanceController 方法 @SaCheckPermission 注解核对 + GlobalExceptionHandler
 *    NotPermissionException → HTTP 403（无有效登录凭据时无法在 live 上取得 403，报告如实标注）；
 * 3) ActionGatewayController 对 ACTION_DRY_RUN_UNSUPPORTED 返回 HTTP 422。
 */
@Tag("integration")
@Tag("local")
class D3WorkflowHttpSecurityTest {

    private static final ObjectMapper OM = new ObjectMapper();
    private static final String BASE = System.getenv("D3_LIVE_BASE") == null || System.getenv("D3_LIVE_BASE").isBlank()
            ? "http://127.0.0.1:8083" : System.getenv("D3_LIVE_BASE");

    @RestController
    @RequestMapping("/__test_security")
    static class ForbiddenFixtureController {
        @SaCheckPermission("workflow:step:edit")
        @GetMapping("/forbidden")
        public Map<String, Object> forbidden() {
            throw new NotPermissionException("workflow:step:edit");
        }

        @GetMapping("/unauthorized")
        public Map<String, Object> unauthorized() {
            throw new NotLoginException("未登录", "login", NotLoginException.NOT_TOKEN);
        }
    }

    @Test
    void b04Live401Mapped403AndB07DryRun422() throws Exception {
        Map<String, Object> report = new LinkedHashMap<>();
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

        int listStatus = -1;
        int invokeStatus = -1;
        String listBody = "";
        String invokeBody = "";
        String liveBlocker = null;
        try {
            HttpResponse<String> listResp = client.send(HttpRequest.newBuilder()
                    .uri(URI.create(BASE + "/d3/workflow-instance/list"))
                    .timeout(Duration.ofSeconds(5)).GET().build(), HttpResponse.BodyHandlers.ofString());
            listStatus = listResp.statusCode();
            listBody = listResp.body();
            HttpResponse<String> invokeResp = client.send(HttpRequest.newBuilder()
                    .uri(URI.create(BASE + "/action/invoke"))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"action\":\"workflow.ai.step\",\"requestKey\":\"live-probe\"}"))
                    .build(), HttpResponse.BodyHandlers.ofString());
            invokeStatus = invokeResp.statusCode();
            invokeBody = invokeResp.body();
            assertEquals(401, listStatus, "未登录访问 /d3/workflow-instance/list 必须 401");
            assertTrue(listBody.contains("401") || listBody.contains("认证失败"),
                    "401 响应体应包含认证失败语义: " + listBody);
            assertEquals(401, invokeStatus, "未登录访问 /action/invoke 必须 401");
        } catch (java.io.IOException e) {
            // live 实例未运行/不可达时不伪造实时结论：如实记录 blocker，改由真实 GlobalExceptionHandler 映射断言证明 401/403
            liveBlocker = e.getClass().getSimpleName() + ": " + e.getMessage()
                    + "（本测试不启动/不重启后端实例；liveBase=" + BASE + "）";
        }

        // 401 / 403：真实 GlobalExceptionHandler 对 Sa-Token 异常的状态码映射 + 真实 D3 控制器 @SaCheckPermission 注解核对
        MockMvc securityMvc = MockMvcBuilders.standaloneSetup(new ForbiddenFixtureController())
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        int mapped401 = securityMvc.perform(get("/__test_security/unauthorized"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401))
                .andReturn().getResponse().getStatus();
        int mapped403 = securityMvc.perform(get("/__test_security/forbidden"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andReturn().getResponse().getStatus();
        Method urge = D3WorkflowInstanceGovernanceController.class.getDeclaredMethod("urge", Map.class);
        Method print = D3WorkflowInstanceGovernanceController.class.getDeclaredMethod("print", Long.class);
        SaCheckPermission urgeAnn = urge.getAnnotation(SaCheckPermission.class);
        SaCheckPermission printAnn = print.getAnnotation(SaCheckPermission.class);
        assertNotNull(urgeAnn, "urge 必须声明 @SaCheckPermission");
        assertNotNull(printAnn, "print 必须声明 @SaCheckPermission");
        assertEquals("workflow:step:edit", urgeAnn.value()[0]);
        assertEquals("workflow:task:query", printAnn.value()[0]);

        // 422：ActionGatewayController 对 dry_run=false 动作调用 dryRun=true 的拒绝语义
        ActionGatewayActionPort port = mock(ActionGatewayActionPort.class);
        Map<String, Object> rejected = new LinkedHashMap<>();
        rejected.put("status", "FAILED");
        rejected.put("code", "ACTION_DRY_RUN_UNSUPPORTED");
        rejected.put("message", "Action 契约未声明支持 dry_run: d30102.decide");
        rejected.put("traceId", "http-dry-422");
        rejected.put("auditId", "audit-dry-422");
        when(port.invoke(any(), any(), any(), any(), any(), anyBoolean(), any(), any())).thenReturn(rejected);
        MockMvc actionMvc = MockMvcBuilders.standaloneSetup(new ActionGatewayController(port))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("action", "d30102.decide");
        body.put("requestKey", "http-dry-422");
        body.put("args", Map.of("id", 1));
        body.put("dryRun", true);
        actionMvc.perform(post("/action/invoke")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(OM.writeValueAsString(body)))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.data.status").value("FAILED"))
                .andExpect(jsonPath("$.data.code").value("ACTION_DRY_RUN_UNSUPPORTED"));

        report.put("liveBase", BASE);
        report.put("liveGetD3WorkflowInstanceListStatus", listStatus);
        report.put("liveGetD3WorkflowInstanceListBody", listBody);
        report.put("livePostActionInvokeStatus", invokeStatus);
        report.put("livePostActionInvokeBody", invokeBody);
        report.put("live401Proven", listStatus == 401 && invokeStatus == 401);
        report.put("liveProbeBlocker", liveBlocker);
        report.put("mockMvc401HttpStatus", mapped401);
        report.put("mockMvc401Proof", "GlobalExceptionHandler NotLoginException→HTTP 401 MockMvc");
        report.put("live403Proven", false);
        report.put("live403Blocker", "本地仅有具备管理员权限的自动登录凭据（e_e2e/压测已在 liveBase=" + BASE
                + " 登录成功），无法构造「已登录但缺权限」的受限账号请求；不猜密码、不绕过登录，"
                + "live 403 改由 @SaCheckPermission 注解核对 + GlobalExceptionHandler MockMvc 映射证明");
        report.put("mapped403HttpStatus", mapped403);
        report.put("mapped403Proof", "真实控制器 @SaCheckPermission 注解核对(urge=workflow:step:edit, "
                + "print=workflow:task:query) + GlobalExceptionHandler NotPermissionException→HTTP 403 MockMvc");
        report.put("dryRunUnsupportedHttpStatus", 422);
        report.put("dryRunUnsupportedBodyCode", "ACTION_DRY_RUN_UNSUPPORTED");
        report.put("recordedAt", LocalDateTime.now().toString());
        writeReport("D3-01-04-http-security", report);
    }

    private static void writeReport(String name, Map<String, Object> data) {
        String dir = System.getenv("D3_WF_REPORT_DIR");
        if (dir == null || dir.isBlank()) {
            return;
        }
        try {
            Path target = Paths.get(dir);
            Files.createDirectories(target);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("test", name);
            body.putAll(data);
            Files.writeString(target.resolve(name + ".json"),
                    OM.writerWithDefaultPrettyPrinter().writeValueAsString(body), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("write report failed: " + e.getMessage(), e);
        }
    }
}
