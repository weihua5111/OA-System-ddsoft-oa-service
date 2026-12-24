package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.service.D2InfoContentActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** D2-09-01 真双轨 API：复用既有业务权限码，委派确定性领域服务。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d2/infocontent")
public class D2InfoContentGovernanceController {

    private final D2InfoContentActionPort port;

    @SaCheckPermission("community:group:query")
    @GetMapping("/list")
    public R<List<SysD2AiProjection>> list(@RequestParam(required = false) String status) {
        return R.ok(port.query(status));
    }

    @SaCheckPermission("community:group:add")
    @PostMapping("/save")
    public R<Map<String, Object>> save(@RequestBody Map<String, Object> body) {
        return R.ok(port.save(str(body.get("bizKey")), str(body.get("payloadJson")), str(body.get("requestKey"))));
    }

    @SaCheckPermission("community:group:add")
    @PostMapping("/ai-draft")
    public R<Map<String, Object>> aiDraft(@RequestBody Map<String, Object> body) {
        return R.ok(port.aiDraft(str(body.get("title")), str(body.get("columnCode")), str(body.get("content")), str(body.get("requestKey"))));
    }

    private String str(Object value) { return value == null ? null : String.valueOf(value); }
    private Long longNum(Object value) {
        return value == null ? null : (value instanceof Number n ? n.longValue() : Long.valueOf(String.valueOf(value)));
    }
}
