package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.PolicyKernelActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Policy Kernel 决策 API：DSL 版本、双审批、冲突检测、决策日志、能力令牌、RBAC 兼容。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/policy/kernel")
public class PolicyKernelController {

    private final PolicyKernelActionPort port;

    @SaCheckPermission("system:config:edit")
    @PostMapping("/policies")
    public R<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        Map<String, Object> dsl = body.get("dsl") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        Integer priority = body.get("priority") == null ? null : Integer.valueOf(String.valueOf(body.get("priority")));
        return R.ok(port.createDraft(str(body.get("code")), str(body.get("version")), priority, str(body.get("effect")), dsl));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/policies/{code}/{version}/submit")
    public R<Map<String, Object>> submit(@PathVariable String code, @PathVariable String version) {
        return R.ok(port.submit(code, version));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/policies/{code}/{version}/approve")
    public R<Map<String, Object>> approve(@PathVariable String code, @PathVariable String version) {
        return R.ok(port.approve(code, version));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/policies/{code}/{version}/rollback")
    public R<Map<String, Object>> rollback(@PathVariable String code, @PathVariable String version) {
        return R.ok(port.rollback(code, version));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/conflicts")
    public R<List<Map<String, Object>>> conflicts() {
        return R.ok(port.conflicts());
    }

    @SaCheckPermission("system:config:list")
    @PostMapping("/policies/{code}/{version}/test")
    public R<Map<String, Object>> test(@PathVariable String code, @PathVariable String version,
                                       @RequestBody(required = false) Map<String, Object> facts) {
        return R.ok(port.test(code, version, facts == null ? Map.of() : facts));
    }

    @SaCheckPermission("system:config:list")
    @PostMapping("/decide")
    public R<Map<String, Object>> decide(@RequestBody Map<String, Object> request) {
        return R.ok(port.decide(request));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/decisions")
    public R<List<Map<String, Object>>> decisions(@RequestParam(required = false) String action,
                                                  @RequestParam(required = false) Long subjectId) {
        return R.ok(port.decisions(action, subjectId));
    }

    @SaCheckPermission("system:config:list")
    @PostMapping("/tokens/verify")
    public R<Map<String, Object>> verify(@RequestBody Map<String, Object> body) {
        return R.ok(port.verifyToken(str(body.get("token")), str(body.get("action")), str(body.get("resourceId"))));
    }

    @SaCheckPermission("system:config:list")
    @PostMapping("/rbac/check")
    public R<Map<String, Object>> rbacCheck(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        Map<String, Object> resource = body.get("resource") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        return R.ok(port.rbacCheck(str(body.get("permission")), resource));
    }

    @SaCheckPermission("system:config:list")
    @PostMapping("/rbac/mask")
    public R<Map<String, Object>> fieldMask(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<String> fields = body.get("fields") instanceof List<?> l ? l.stream().map(String::valueOf).toList() : List.of();
        return R.ok(port.fieldMask(fields));
    }

    private String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }
}