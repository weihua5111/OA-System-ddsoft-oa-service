package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.SysD3WorkflowModel;
import org.flowengine.system.service.D3WorkflowModelActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** D3-01-01 Workflow 模型/设计器/步骤/变量/权限 API。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d3/workflow-model")
public class D3WorkflowModelGovernanceController {

    private final D3WorkflowModelActionPort port;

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
    @PostMapping("/save")
    public R<Map<String, Object>> save(@RequestBody Map<String, Object> body) {
        return R.ok(port.save(str(body.get("modelJson")), str(body.get("requestKey")),
                Boolean.TRUE.equals(body.get("aiOriginated"))));
    }

    @SaCheckPermission("workflow:step:edit")
    @PostMapping("/publish")
    public R<Map<String, Object>> publish(@RequestBody Map<String, Object> body) {
        Object id = body.get("id");
        return R.ok(port.publish(id == null ? null : Long.valueOf(String.valueOf(id)),
                Boolean.TRUE.equals(body.get("aiOriginated"))));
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
