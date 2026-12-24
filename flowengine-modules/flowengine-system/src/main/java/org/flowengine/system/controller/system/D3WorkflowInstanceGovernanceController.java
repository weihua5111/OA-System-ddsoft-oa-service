package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.SysD3WorkflowInstance;
import org.flowengine.system.service.D3WorkflowInstanceActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** D3-01-02 Workflow 实例/审批/待办/撤回/转办/打印 API。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d3/workflow-instance")
public class D3WorkflowInstanceGovernanceController {

    private final D3WorkflowInstanceActionPort port;

    @SaCheckPermission("workflow:step:edit")
    @PostMapping("/start")
    public R<Map<String, Object>> start(@RequestBody Map<String, Object> body) {
        return R.ok(port.start(body, str(body.get("requestKey"))));
    }

    @SaCheckPermission("workflow:task:query")
    @GetMapping("/list")
    public R<List<SysD3WorkflowInstance>> list(@RequestParam(required = false) String status,
                                               @RequestParam(required = false) String modelKey) {
        return R.ok(port.query(status, modelKey));
    }

    @SaCheckPermission("workflow:task:query")
    @GetMapping("/todo")
    public R<List<SysD3WorkflowInstance>> todo() {
        return R.ok(port.todo());
    }

    @SaCheckPermission("workflow:step:edit")
    @PostMapping("/approve")
    public R<Map<String, Object>> approve(@RequestBody Map<String, Object> body) {
        return R.ok(port.approve(longVal(body.get("id")), str(body.get("comment"))));
    }

    @SaCheckPermission("workflow:task:reject")
    @PostMapping("/reject")
    public R<Map<String, Object>> reject(@RequestBody Map<String, Object> body) {
        return R.ok(port.reject(longVal(body.get("id")), str(body.get("comment"))));
    }

    @SaCheckPermission("workflow:task:forward")
    @PostMapping("/transfer")
    public R<Map<String, Object>> transfer(@RequestBody Map<String, Object> body) {
        return R.ok(port.transfer(longVal(body.get("id")), longVal(body.get("toUserId"))));
    }

    @SaCheckPermission("workflow:step:edit")
    @PostMapping("/withdraw")
    public R<Map<String, Object>> withdraw(@RequestBody Map<String, Object> body) {
        return R.ok(port.withdraw(longVal(body.get("id"))));
    }

    @SaCheckPermission("workflow:step:edit")
    @PostMapping("/urge")
    public R<Map<String, Object>> urge(@RequestBody Map<String, Object> body) {
        return R.ok(port.urge(longVal(body.get("id"))));
    }

    @SaCheckPermission("workflow:task:query")
    @GetMapping("/flow-chart")
    public R<Map<String, Object>> flowChart(@RequestParam Long id) {
        return R.ok(port.flowChart(id));
    }

    @SaCheckPermission("workflow:task:query")
    @GetMapping("/print")
    public R<Map<String, Object>> print(@RequestParam Long id) {
        return R.ok(port.print(id));
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Long longVal(Object value) {
        return value == null ? null : Long.valueOf(String.valueOf(value));
    }
}
