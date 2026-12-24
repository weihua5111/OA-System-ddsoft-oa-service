package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.system.service.EvalOpsActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** EvalOps 与发布治理入口：全部委托 Action 内核，不直接访问数据库。 */
@RestController
@RequestMapping("/evalops")
@RequiredArgsConstructor
public class EvalOpsController extends BaseController {
    private final EvalOpsActionPort actionPort;

    @SaCheckPermission("system:config:list")
    @PostMapping("/suites")
    public R<Map<String, Object>> registerSuite(@RequestBody Map<String, Object> body) { return R.ok(actionPort.registerSuite(body)); }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/suites/{code}/run")
    public R<Map<String, Object>> run(@PathVariable String code, @RequestParam(required = false) String version, @RequestParam(required = false) String traceRef) {
        return R.ok(actionPort.runSuite(code, version, traceRef));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/runs/{runId}/replay")
    public R<Map<String, Object>> replay(@PathVariable Long runId) { return R.ok(actionPort.replayRun(runId)); }

    @SaCheckPermission("system:config:list")
    @GetMapping("/gate")
    public R<Map<String, Object>> gate(@RequestParam String targetType, @RequestParam String targetVersion) { return R.ok(actionPort.ciGate(targetType, targetVersion)); }

    @SaCheckPermission("system:config:list")
    @GetMapping("/failures")
    public R<List<Map<String, Object>>> failures(@RequestParam(required = false) String status) { return R.ok(actionPort.failures(status)); }

    @SaCheckPermission("system:config:list")
    @PostMapping("/simulate")
    public R<Map<String, Object>> simulate(@RequestBody(required = false) List<Object> events) { return R.ok(actionPort.simulate(events)); }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/releases")
    public R<Map<String, Object>> createRelease(@RequestBody Map<String, Object> body) { return R.ok(actionPort.createRelease(body)); }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/releases/{planId}/{action}")
    public R<Map<String, Object>> advance(@PathVariable Long planId, @PathVariable String action) { return R.ok(actionPort.advanceRelease(planId, action)); }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/releases/{planId}/metrics")
    public R<Map<String, Object>> metrics(@PathVariable Long planId, @RequestBody(required = false) Map<String, Object> body) { return R.ok(actionPort.reportMetrics(planId, body)); }

    @SaCheckPermission("system:config:list")
    @GetMapping("/releases/{planId}/route")
    public R<Map<String, Object>> route(@PathVariable Long planId, @RequestParam(required = false) String subject) { return R.ok(actionPort.routeTraffic(planId, subject)); }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/evolution")
    public R<Map<String, Object>> propose(@RequestBody Map<String, Object> body) { return R.ok(actionPort.proposeEvolution(body)); }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/evolution/{id}/approve")
    public R<Map<String, Object>> approve(@PathVariable Long id, @RequestParam(defaultValue = "true") boolean approved) { return R.ok(actionPort.approveEvolution(id, approved)); }
}
