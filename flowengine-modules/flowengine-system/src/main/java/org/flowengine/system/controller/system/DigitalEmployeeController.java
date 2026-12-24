package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.DigitalEmployeeActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
@RestController
@RequestMapping("/digital-employees")
public class DigitalEmployeeController {
    private final DigitalEmployeeActionPort port;

    @SaCheckPermission("system:config:edit")
    @PostMapping
    public R<Map<String, Object>> register(@RequestBody Map<String, Object> body) { return R.ok(port.register(body)); }

    @SaCheckPermission("system:config:list")
    @GetMapping
    public R<List<Map<String, Object>>> catalog() { return R.ok(port.catalog()); }

    @SaCheckPermission("system:config:list")
    @GetMapping("/{code}")
    public R<Map<String, Object>> get(@PathVariable String code) { return R.ok(port.get(code)); }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/{code}/{action:onboard|activate|disable|archive}")
    public R<Map<String, Object>> transition(@PathVariable String code, @PathVariable String action) {
        return R.ok(port.transition(code, action));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/{code}/upgrade")
    public R<Map<String, Object>> upgrade(@PathVariable String code, @RequestBody Map<String, Object> body) {
        return R.ok(port.upgrade(code, body));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/{code}/rollback")
    public R<Map<String, Object>> rollback(@PathVariable String code) { return R.ok(port.rollback(code)); }


    @SaCheckPermission("system:config:edit")
    @PostMapping("/bootstrap")
    public R<Map<String, Object>> bootstrap() { return R.ok(port.bootstrapRoster()); }

    @SaCheckPermission("system:config:list")
    @GetMapping("/{code}/kpi")
    public R<Map<String, Object>> kpi(@PathVariable String code) { return R.ok(port.kpi(code)); }
    @SaCheckPermission("system:config:list")
    @GetMapping("/{code}/permission-check")
    public R<Map<String, Object>> check(@PathVariable String code, @RequestParam String permission) {
        return R.ok(port.checkPermission(code, permission));
    }
}
