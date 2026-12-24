package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.ContextEnvelopeActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 上下文组装 API：传统页面与 Agent 共用同一 Context Envelope。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/context")
public class ContextEnvelopeController {

    private final ContextEnvelopeActionPort port;

    @SaCheckPermission("system:config:list")
    @PostMapping("/envelope")
    public R<Map<String, Object>> build(@RequestBody Map<String, Object> body) {
        String objectType = body.get("objectType") == null ? null : String.valueOf(body.get("objectType"));
        Long objectId = body.get("objectId") == null ? null : Long.valueOf(String.valueOf(body.get("objectId")));
        String purpose = body.get("purpose") == null ? null : String.valueOf(body.get("purpose"));
        Integer budget = body.get("tokenBudget") == null ? null : Integer.valueOf(String.valueOf(body.get("tokenBudget")));
        String focus = body.get("focus") == null ? null : String.valueOf(body.get("focus"));
        String caller = body.get("caller") == null ? "classic" : String.valueOf(body.get("caller"));
        return R.ok(port.build(objectType, objectId, purpose, budget, focus, caller));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/cache/evict")
    public R<Map<String, Object>> evict(@RequestParam String objectType, @RequestParam Long objectId) {
        return R.ok(port.evict(objectType, objectId));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/cache/stats")
    public R<Map<String, Object>> stats() {
        return R.ok(port.cacheStats());
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/snapshot/{snapshotId}")
    public R<Map<String, Object>> replay(@PathVariable Long snapshotId) {
        return R.ok(port.replay(snapshotId));
    }
}