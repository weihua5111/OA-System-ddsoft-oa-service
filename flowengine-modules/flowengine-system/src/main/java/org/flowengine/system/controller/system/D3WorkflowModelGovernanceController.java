package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.SysD3WorkflowModel;
import org.flowengine.system.service.D3WorkflowModelActionPort;
import org.flowengine.system.service.impl.D3AuditTrailService;
import org.flowengine.system.service.impl.D3ClassicRestAudit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** D3-01-01 Workflow 模型/设计器/步骤/变量/权限 API。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d3/workflow-model")
public class D3WorkflowModelGovernanceController {

    private final D3WorkflowModelActionPort port;

    /** 经典 REST 渠道审计账本（同事务写入；单测直接 new 时为空则跳过）。 */
    @Autowired(required = false)
    private D3AuditTrailService auditTrail;

    public void setAuditTrail(D3AuditTrailService auditTrail) {
        this.auditTrail = auditTrail;
    }

    @SaCheckPermission("workflow:step:query")
    @GetMapping("/list")
    public R<List<SysD3WorkflowModel>> list(@RequestParam(required = false) String status,
                                            @RequestParam(required = false) String modelKey) {
        return R.ok(port.query(status, modelKey));
    }

    @SaCheckPermission("workflow:step:query")
    @PostMapping("/validate")
    public R<Map<String, Object>> validate(@RequestBody Map<String, Object> body) {
        return R.ok(port.validate(str(body.get("modelJson"))));
    }

    @SaCheckPermission("workflow:step:edit")
    @Transactional(rollbackFor = Exception.class)
    @PostMapping("/save")
    public R<Map<String, Object>> save(@RequestBody Map<String, Object> body) {
        long start = System.nanoTime();
        String requestKey = str(body.get("requestKey"));
        Map<String, Object> result = port.save(str(body.get("modelJson")), requestKey,
                Boolean.TRUE.equals(body.get("aiOriginated")));
        D3ClassicRestAudit.recordSuccess(auditTrail, "d30101.save", "L1", "COMMAND", requestKey, body,
                result, (System.nanoTime() - start) / 1_000_000L);
        return R.ok(result);
    }

    @SaCheckPermission("workflow:step:edit")
    @Transactional(rollbackFor = Exception.class)
    @PostMapping("/publish")
    public R<Map<String, Object>> publish(@RequestBody Map<String, Object> body) {
        long start = System.nanoTime();
        String requestKey = str(body.get("requestKey"));
        Object id = body.get("id");
        Map<String, Object> result = port.publish(id == null ? null : Long.valueOf(String.valueOf(id)),
                Boolean.TRUE.equals(body.get("aiOriginated")));
        D3ClassicRestAudit.recordSuccess(auditTrail, "d30101.publish", "L3", "COMMAND", requestKey, body,
                result, (System.nanoTime() - start) / 1_000_000L);
        return R.ok(result);
    }

    @SaCheckPermission("workflow:step:query")
    @GetMapping("/registry")
    public R<Map<String, Object>> registry() {
        return R.ok(port.registry());
    }

    @SaCheckPermission("workflow:step:query")
    @GetMapping("/render")
    public R<Map<String, Object>> render(@RequestParam Long id) {
        return R.ok(port.render(id));
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
