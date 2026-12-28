package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Action Manifest 网关 API（D1-03-01 / D1-03-02）：
 * 传统页面、插件与 Agent 共用同一能力目录与风险/HITL/幂等/审计闸门。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/action")
public class ActionGatewayController {

    /** 经典 REST 内部归属标识：仅允许进程内适配器产生，禁止经 HTTP 入口透传。 */
    private static final String STUDIO_REST_CALLER = "studio-rest";
    private static final String STUDIO_REST_PREFIX = "studio-rest:";

    private final ActionGatewayActionPort port;

    @SaCheckPermission("system:config:list")
    @GetMapping("/manifest")
    public R<Map<String, Object>> discover(@RequestParam(required = false) String agentAllowed,
                                           @RequestParam(required = false) String risk,
                                           @RequestParam(required = false) String capabilityType) {
        return R.ok(port.discover(agentAllowed, risk, capabilityType));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/manifest/{actionCode}")
    public R<Map<String, Object>> manifest(@PathVariable String actionCode,
                                           @RequestParam(required = false) String version) {
        return R.ok(port.manifest(actionCode, version));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/manifest/register")
    public R<Map<String, Object>> register(@RequestBody Map<String, Object> body) {
        String action = body.get("action") == null ? "" : String.valueOf(body.get("action"));
        String version = body.get("version") == null ? "" : String.valueOf(body.get("version"));
        @SuppressWarnings("unchecked")
        Map<String, Object> manifest = body.get("manifest") instanceof Map<?, ?> m
                ? (Map<String, Object>) m : body;
        return R.ok(port.register(action, version, manifest));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/manifest/{actionCode}/{version}/activate")
    public R<Map<String, Object>> activate(@PathVariable String actionCode, @PathVariable String version) {
        return R.ok(port.activate(actionCode, version));
    }

    @SaCheckPermission("system:action:invoke")
    @PostMapping("/invoke")
    public R<Map<String, Object>> invoke(@RequestBody Map<String, Object> body, HttpServletResponse response) {
        String actionCode = str(body.get("action"));
        String version = str(body.get("version"));
        String requestKey = str(body.get("requestKey"));
        // P0-2 安全加固：studio-rest 归属标识只应由服务端内部适配器产生（StudioWriteActionGatewayAdapter 等），
        // 若允许 HTTP 客户端伪造 caller/requestKey 为 studio-rest 系，普通用户可借此让自己的 L2 待确认单
        // 命中网关的「经典 REST 本人自确认」分支绕过审批权限。这里在入口显式拒绝，不静默改写幂等键。
        String rawCaller = str(body.get("caller"));
        String caller = rawCaller == null || rawCaller.isBlank() ? "classic" : rawCaller.trim();
        if (STUDIO_REST_CALLER.equals(caller) || caller.startsWith(STUDIO_REST_PREFIX)) {
            throw new ServiceException("[ACTION_CALLER_FORBIDDEN] 经典 REST 归属标识仅限服务端内部使用");
        }
        if (requestKey != null && requestKey.trim().startsWith(STUDIO_REST_PREFIX)) {
            throw new ServiceException("[ACTION_REQUEST_KEY_FORBIDDEN] 经典 REST 归属幂等键仅限服务端内部使用");
        }
        String confirmCode = str(body.get("confirmCode"));
        boolean agent = Boolean.TRUE.equals(body.get("agent"));
        Boolean dryRun = body.get("dryRun") instanceof Boolean b ? b : null;
        @SuppressWarnings("unchecked")
        Map<String, Object> args = body.get("args") instanceof Map<?, ?> m
                ? (Map<String, Object>) m : Map.of();
        Map<String, Object> result;
        try {
            result = port.invoke(actionCode, version, args, requestKey, caller, agent, confirmCode, dryRun);
        } catch (ServiceException ex) {
            // 规范 §11.3 / §16.6：网关内部拒绝（如 ACTION_OUTPUT_INVALID / ACTION_EXECUTION_FAILED）
            // 同样必须映射 HTTP 状态并返回失败信封，不得包装成 HTTP 200 + code=200 假成功。
            String raw = ex.getMessage() == null ? "[ACTION_EXECUTION_FAILED]" : ex.getMessage();
            String errorCode = bracketCode(raw);
            int status = httpStatusFor(errorCode);
            if (response != null && status > 0) {
                response.setStatus(status);
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("status", "FAILED");
            data.put("code", errorCode);
            data.put("message", stripBracket(raw, errorCode));
            data.put("errorCode", errorCode);
            data.put("traceId", requestKey);
            data.put("fieldErrors", List.of());
            return failureEnvelope(errorCode, raw, status, data);
        }
        if (result == null) {
            return R.ok(result);
        }
        int status = applyHttpStatus(response, result);
        if ("FAILED".equals(String.valueOf(result.get("status")))) {
            String rawCode = str(result.get("code"));
            String errorCode = rawCode == null || rawCode.isBlank() ? "ACTION_EXECUTION_FAILED" : rawCode;
            String message = str(result.get("message"));
            String msg = message == null ? "" : message;
            if (!msg.startsWith("[" + errorCode + "]")) {
                msg = "[" + errorCode + "] " + msg;
            }
            // 保留原 outcome 字段（status/code/message 等）兼容既有前端/调用方，同时补齐 §11.3 失败信封字段。
            Map<String, Object> data = new LinkedHashMap<>(result);
            data.put("errorCode", errorCode);
            if (data.get("traceId") == null) {
                data.put("traceId", requestKey);
            }
            data.put("fieldErrors", List.of());
            return failureEnvelope(errorCode, msg, status, data);
        }
        return R.ok(result);
    }

    private static final Pattern BRACKET_CODE = Pattern.compile("^\\[([A-Z0-9_]+)\\]");

    private static String bracketCode(String message) {
        if (message != null) {
            Matcher m = BRACKET_CODE.matcher(message.trim());
            if (m.find()) {
                return m.group(1);
            }
        }
        return "ACTION_EXECUTION_FAILED";
    }

    private static String stripBracket(String message, String errorCode) {
        if (message == null) {
            return "";
        }
        String prefix = "[" + errorCode + "]";
        String out = message.trim();
        return out.startsWith(prefix) ? out.substring(prefix.length()).trim() : out;
    }

    /** 规范 §16.6：失败信封 code 非 200（取映射后的 HTTP 状态；无映射取 500），msg 以 [ERROR_CODE] 开头。 */
    private static R<Map<String, Object>> failureEnvelope(String errorCode, String msg, int httpStatus,
                                                          Map<String, Object> data) {
        int code = httpStatus > 0 ? httpStatus : R.FAIL;
        String text = msg == null ? "" : msg;
        if (errorCode != null && !errorCode.isBlank() && !text.startsWith("[" + errorCode + "]")) {
            text = "[" + errorCode + "] " + text;
        }
        return new R<>(code, text, data);
    }

    /** 失败语义按规范 §11.3 映射 HTTP 状态码（如 dry_run=false 调 dryRun=true → 422；输出不符 Schema → 500）。 */
    private static int applyHttpStatus(HttpServletResponse response, Map<String, Object> result) {
        if (result == null || !"FAILED".equals(String.valueOf(result.get("status")))) {
            return 0;
        }
        String code = result.get("code") == null ? "" : String.valueOf(result.get("code"));
        int status = httpStatusFor(code);
        if (response != null && status > 0) {
            response.setStatus(status);
        }
        return status;
    }

    private static int httpStatusFor(String code) {
        if (code == null) {
            return 0;
        }
        return switch (code) {
            case "ACTION_NOT_FOUND" -> HttpServletResponse.SC_NOT_FOUND;
            case "ACTION_UNAUTHENTICATED" -> HttpServletResponse.SC_UNAUTHORIZED;
            case "ACTION_TENANT_MISMATCH", "ACTION_FORBIDDEN" -> HttpServletResponse.SC_FORBIDDEN;
            case "ACTION_PRECONDITION_FAILED", "ACTION_STATE_CONFLICT", "ACTION_CONFIRMATION_REQUIRED",
                 "ACTION_APPROVAL_REQUIRED", "ACTION_APPROVAL_EXPIRED", "ACTION_IDEMPOTENCY_CONFLICT",
                 "ACTION_IN_PROGRESS", "ACTION_IN_FLIGHT" -> HttpServletResponse.SC_CONFLICT;
            case "ACTION_DRY_RUN_UNSUPPORTED", "ACTION_SCHEMA_INVALID", "ACTION_INPUT_INVALID",
                 "ACTION_EXECUTION_FAILED", "ACTION_IDEMPOTENCY_KEY_REQUIRED" -> 422;
            case "ACTION_OUTPUT_INVALID" -> HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
            default -> 0;
        };
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/hitl/{hitlId}/confirm")
    public R<Map<String, Object>> confirm(@PathVariable Long hitlId, @RequestBody Map<String, Object> body) {
        String decision = str(body.get("decision"));
        // P0-1 安全加固：不采信请求体中的 approverId / dualReview：
        // approverId 固定传 null，由服务端取当前登录用户，防止持有 system:config:edit 者冒用他人身份完成复核；
        // dualReview 传 true 仅占位（接口签名兼容），是否双人复核由服务端按风险等级强制判定。
        return R.ok(port.confirm(hitlId, decision, null, true));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/invocation/{invocationId}/compensate")
    public R<Map<String, Object>> compensate(@PathVariable Long invocationId,
                                            @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> args = body == null ? Map.of() : body;
        Object inner = args.get("args");
        Map<String, Object> callArgs = inner instanceof Map<?, ?> m ? castArgs(m) : args;
        return R.ok(port.compensate(invocationId, callArgs));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castArgs(Map<?, ?> m) {
        Map<String, Object> out = new java.util.LinkedHashMap<>();
        m.forEach((k, v) -> out.put(String.valueOf(k), v));
        return out;
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/audit")
    public R<Map<String, Object>> audit(@RequestParam(required = false) String actionCode,
                                        @RequestParam(required = false) Integer limit) {
        return R.ok(port.audit(actionCode, limit));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/stats")
    public R<Map<String, Object>> stats() {
        return R.ok(port.stats());
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }
}
