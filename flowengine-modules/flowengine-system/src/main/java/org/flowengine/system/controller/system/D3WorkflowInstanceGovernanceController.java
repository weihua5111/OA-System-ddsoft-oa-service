package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.SysD3WorkflowInstance;
import org.flowengine.system.service.D3WorkflowInstanceActionPort;
import org.flowengine.system.service.impl.D3AuditTrailService;
import org.flowengine.system.service.impl.D3ClassicRestAudit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** D3-01-02 Workflow 实例/审批/待办/撤回/转办/打印 API。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d3/workflow-instance")
public class D3WorkflowInstanceGovernanceController {

    private final D3WorkflowInstanceActionPort port;

    /** 经典 REST 渠道审计账本（同事务写入；单测直接 new 时为空则跳过）。 */
    @Autowired(required = false)
    private D3AuditTrailService auditTrail;

    public void setAuditTrail(D3AuditTrailService auditTrail) {
        this.auditTrail = auditTrail;
    }

    @SaCheckPermission("workflow:step:edit")
    @Transactional(rollbackFor = Exception.class)
    @PostMapping("/start")
    public R<Map<String, Object>> start(@RequestBody Map<String, Object> body) {
        long start = System.nanoTime();
        String requestKey = str(body.get("requestKey"));
        Map<String, Object> result = port.start(body, requestKey);
        D3ClassicRestAudit.recordSuccess(auditTrail, "d30102.start", "L1", "COMMAND", requestKey, body,
                result, (System.nanoTime() - start) / 1_000_000L);
        return R.ok(result);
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
    @Transactional(rollbackFor = Exception.class)
    @PostMapping("/approve")
    public R<Map<String, Object>> approve(@RequestBody Map<String, Object> body) {
        long start = System.nanoTime();
        String requestKey = str(body.get("requestKey"));
        Map<String, Object> result = port.approve(longVal(body.get("id")), str(body.get("comment")));
        D3ClassicRestAudit.recordSuccess(auditTrail, "d30102.decide", "L3", "COMMAND", requestKey, body,
                result, (System.nanoTime() - start) / 1_000_000L);
        return R.ok(result);
    }

    @SaCheckPermission("workflow:task:reject")
    @Transactional(rollbackFor = Exception.class)
    @PostMapping("/reject")
    public R<Map<String, Object>> reject(@RequestBody Map<String, Object> body) {
        long start = System.nanoTime();
        String requestKey = str(body.get("requestKey"));
        Map<String, Object> result = port.reject(longVal(body.get("id")), str(body.get("comment")));
        D3ClassicRestAudit.recordSuccess(auditTrail, "d30102.decide", "L3", "COMMAND", requestKey, body,
                result, (System.nanoTime() - start) / 1_000_000L);
        return R.ok(result);
    }

    @SaCheckPermission("workflow:task:forward")
    @Transactional(rollbackFor = Exception.class)
    @PostMapping("/transfer")
    public R<Map<String, Object>> transfer(@RequestBody Map<String, Object> body) {
        long start = System.nanoTime();
        String requestKey = str(body.get("requestKey"));
        Map<String, Object> result = port.transfer(longVal(body.get("id")), longVal(body.get("toUserId")));
        D3ClassicRestAudit.recordSuccess(auditTrail, "d30102.transfer", "L3", "COMMAND", requestKey, body,
                result, (System.nanoTime() - start) / 1_000_000L);
        return R.ok(result);
    }

    @SaCheckPermission("workflow:step:edit")
    @Transactional(rollbackFor = Exception.class)
    @PostMapping("/withdraw")
    public R<Map<String, Object>> withdraw(@RequestBody Map<String, Object> body) {
        long start = System.nanoTime();
        String requestKey = str(body.get("requestKey"));
        Map<String, Object> result = port.withdraw(longVal(body.get("id")));
        D3ClassicRestAudit.recordSuccess(auditTrail, "d30102.decide", "L3", "COMMAND", requestKey, body,
                result, (System.nanoTime() - start) / 1_000_000L);
        return R.ok(result);
    }

    @SaCheckPermission("workflow:step:edit")
    @Transactional(rollbackFor = Exception.class)
    @PostMapping("/urge")
    public R<Map<String, Object>> urge(@RequestBody Map<String, Object> body) {
        long start = System.nanoTime();
        String requestKey = str(body.get("requestKey"));
        Map<String, Object> result = port.urge(longVal(body.get("id")));
        D3ClassicRestAudit.recordSuccess(auditTrail, "d30102.decide", "L3", "COMMAND", requestKey, body,
                result, (System.nanoTime() - start) / 1_000_000L);
        return R.ok(result);
    }

    @SaCheckPermission("workflow:task:query")
    @GetMapping("/flow-chart")
    public R<Map<String, Object>> flowChart(@RequestParam Long id) {
        return R.ok(port.flowChart(id));
    }

    @SaCheckPermission("workflow:task:query")
    @Transactional(rollbackFor = Exception.class)
    @GetMapping("/print")
    public R<Map<String, Object>> print(@RequestParam Long id) {
        long start = System.nanoTime();
        Map<String, Object> result = port.print(id);
        Map<String, Object> input = new java.util.LinkedHashMap<>();
        input.put("id", id);
        D3ClassicRestAudit.recordSuccess(auditTrail, "d30102.decide", "L3", "COMMAND", null, input,
                result, (System.nanoTime() - start) / 1_000_000L);
        return R.ok(result);
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Long longVal(Object value) {
        return value == null ? null : Long.valueOf(String.valueOf(value));
    }
}
