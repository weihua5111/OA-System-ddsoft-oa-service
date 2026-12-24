package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.service.D2WorkbenchActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** D2-01-01 真双轨 API：复用既有业务权限码，委派确定性领域服务。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d2/workbench")
public class D2WorkbenchGovernanceController {

    private final D2WorkbenchActionPort port;

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/list")
    public R<List<SysD2AiProjection>> list(@RequestParam(required = false) String status) {
        return R.ok(port.query(status));
    }

    @SaCheckPermission("portal:layout:edit")
    @PostMapping("/save")
    public R<Map<String, Object>> save(@RequestBody Map<String, Object> body) {
        return R.ok(port.save(str(body.get("bizKey")), str(body.get("payloadJson")), str(body.get("requestKey"))));
    }

    @SaCheckPermission("portal:layout:edit")
    @PostMapping("/ai-view")
    public R<Map<String, Object>> applyAiView(@RequestBody Map<String, Object> body) {
        return R.ok(port.applyAiView(str(body.get("viewMode")), str(body.get("cardsJson")), str(body.get("requestKey"))));
    }

    private String str(Object value) { return value == null ? null : String.valueOf(value); }
    private Long longNum(Object value) {
        return value == null ? null : (value instanceof Number n ? n.longValue() : Long.valueOf(String.valueOf(value)));
    }
}
