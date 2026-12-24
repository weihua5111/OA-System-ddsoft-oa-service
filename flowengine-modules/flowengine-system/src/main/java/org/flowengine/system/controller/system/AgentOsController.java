package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.AgentOsActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Agent OS：任务 DAG、执行、取消、人工恢复、重规划与 Span 追踪。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/agent-os")
public class AgentOsController {

    private final AgentOsActionPort port;

    @SaCheckPermission("system:config:edit")
    @PostMapping("/tasks")
    public R<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        Map<String, Object> inputs = body.get("inputs") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        Integer maxSteps = body.get("maxSteps") == null ? null : Integer.valueOf(String.valueOf(body.get("maxSteps")));
        @SuppressWarnings("unchecked")
        Map<String, Object> budgets = body.get("budgets") instanceof Map<?, ?> bm ? (Map<String, Object>) bm : Map.of();
        return R.ok(port.createTask(str(body.get("taskType")), str(body.get("intent")), str(body.get("goal")), inputs, maxSteps, budgets));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/tasks/{taskId}/execute")
    public R<Map<String, Object>> execute(@PathVariable Long taskId) {
        return R.ok(port.executeTask(taskId));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/tasks/{taskId}")
    public R<Map<String, Object>> get(@PathVariable Long taskId) {
        return R.ok(port.getTask(taskId));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/tasks")
    public R<List<Map<String, Object>>> list(@RequestParam(required = false) String status) {
        return R.ok(port.listTasks(status));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/tasks/{taskId}/cancel")
    public R<Map<String, Object>> cancel(@PathVariable Long taskId) {
        return R.ok(port.cancelTask(taskId));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/tasks/{taskId}/resume")
    public R<Map<String, Object>> resume(@PathVariable Long taskId, @RequestBody Map<String, Object> body) {
        boolean approved = Boolean.parseBoolean(String.valueOf(body.get("approved")));
        return R.ok(port.resumeTask(taskId, approved, str(body.get("comment"))));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/tasks/{taskId}/replan")
    public R<Map<String, Object>> replan(@PathVariable Long taskId, @RequestBody Map<String, Object> body) {
        return R.ok(port.replanTask(taskId, str(body.get("reason"))));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/trace")
    public R<List<Map<String, Object>>> trace(@RequestParam(required = false) String correlationId) {
        return R.ok(port.trace(correlationId));
    }


    @SaCheckPermission("system:config:list")
    @GetMapping("/tasks/{taskId}/budget")
    public R<Map<String, Object>> budget(@PathVariable Long taskId) {
        return R.ok(port.getBudget(taskId));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/dead-letters")
    public R<List<Map<String, Object>>> deadLetters(@RequestParam(required = false) String status) {
        return R.ok(port.deadLetters(status));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/dead-letters/{deadId}/replay")
    public R<Map<String, Object>> replay(@PathVariable Long deadId) {
        return R.ok(port.replayDeadLetter(deadId));
    }
    private String str(Object o) { return o == null ? null : String.valueOf(o); }
}
