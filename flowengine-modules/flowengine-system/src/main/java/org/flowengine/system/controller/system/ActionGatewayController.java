package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Action Manifest 网关 API（D1-03-01 / D1-03-02）：
 * 传统页面、插件与 Agent 共用同一能力目录与风险/HITL/幂等/审计闸门。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/action")
public class ActionGatewayController {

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
    public R<Map<String, Object>> invoke(@RequestBody Map<String, Object> body) {
        String actionCode = str(body.get("action"));
        String version = str(body.get("version"));
        String requestKey = str(body.get("requestKey"));
        String caller = str(body.get("caller"));
        String confirmCode = str(body.get("confirmCode"));
        boolean agent = Boolean.TRUE.equals(body.get("agent"));
        Boolean dryRun = body.get("dryRun") instanceof Boolean b ? b : null;
        @SuppressWarnings("unchecked")
        Map<String, Object> args = body.get("args") instanceof Map<?, ?> m
                ? (Map<String, Object>) m : Map.of();
        return R.ok(port.invoke(actionCode, version, args, requestKey, caller, agent, confirmCode, dryRun));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/hitl/{hitlId}/confirm")
    public R<Map<String, Object>> confirm(@PathVariable Long hitlId, @RequestBody Map<String, Object> body) {
        String decision = str(body.get("decision"));
        Long approverId = body.get("approverId") == null ? null : Long.valueOf(String.valueOf(body.get("approverId")));
        boolean dualReview = Boolean.TRUE.equals(body.get("dualReview"));
        return R.ok(port.confirm(hitlId, decision, approverId, dualReview));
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
