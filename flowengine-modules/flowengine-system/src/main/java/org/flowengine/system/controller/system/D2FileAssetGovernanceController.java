package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.service.D2FileAssetActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** D2-08-01 真双轨 API：复用既有业务权限码，委派确定性领域服务。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d2/fileasset")
public class D2FileAssetGovernanceController {

    private final D2FileAssetActionPort port;

    @SaCheckPermission("workbench:file:list")
    @GetMapping("/list")
    public R<List<SysD2AiProjection>> list(@RequestParam(required = false) String status) {
        return R.ok(port.query(status));
    }

    @SaCheckPermission("workbench:file:save")
    @PostMapping("/save")
    public R<Map<String, Object>> save(@RequestBody Map<String, Object> body) {
        return R.ok(port.save(str(body.get("bizKey")), str(body.get("payloadJson")), str(body.get("requestKey"))));
    }

    @SaCheckPermission("workbench:file:save")
    @PostMapping("/rename-file")
    public R<Map<String, Object>> renameFile(@RequestBody Map<String, Object> body) {
        return R.ok(port.renameFile(longNum(body.get("fileId")), str(body.get("newName")), str(body.get("requestKey"))));
    }

    private String str(Object value) { return value == null ? null : String.valueOf(value); }
    private Long longNum(Object value) {
        return value == null ? null : (value instanceof Number n ? n.longValue() : Long.valueOf(String.valueOf(value)));
    }
}
