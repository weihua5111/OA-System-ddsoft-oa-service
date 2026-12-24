package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.AgentMeshActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
@RestController
@RequestMapping("/agent-mesh")
public class AgentMeshController {
    private final AgentMeshActionPort port;

    @SaCheckPermission("system:config:edit")
    @PostMapping("/agents")
    public R<Map<String, Object>> register(@RequestBody Map<String, Object> body) { return R.ok(port.registerAgent(body)); }

    @SaCheckPermission("system:config:list")
    @GetMapping("/agents")
    public R<List<Map<String, Object>>> discover(@RequestParam(required = false) String capability,
                                                 @RequestParam(required = false) String action) {
        return R.ok(port.discover(capability, action));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/collabs")
    public R<Map<String, Object>> start(@RequestBody Map<String, Object> body) {
        return R.ok(port.startCollab(str(body.get("scenario")), str(body.get("goal")), str(body.get("initiator"))));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/collabs/{collabId}")
    public R<Map<String, Object>> get(@PathVariable Long collabId) { return R.ok(port.getCollab(collabId)); }

    @SaCheckPermission("system:config:list")
    @GetMapping("/collabs")
    public R<List<Map<String, Object>>> list(@RequestParam(required = false) String scenario) { return R.ok(port.listCollabs(scenario)); }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/collabs/{collabId}/handoff")
    public R<Map<String, Object>> handoff(@PathVariable Long collabId, @RequestBody Map<String, Object> body) {
        return R.ok(port.handoff(collabId, body));
    }

    @SaCheckPermission("system:config:edit")
    @PatchMapping("/collabs/{collabId}/blackboard")
    public R<Map<String, Object>> blackboard(@PathVariable Long collabId, @RequestBody Map<String, Object> body) {
        return R.ok(port.updateBlackboard(collabId, body));
    }

    private String str(Object o) { return o == null ? null : String.valueOf(o); }
}
