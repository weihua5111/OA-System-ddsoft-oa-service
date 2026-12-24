package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.OntologyRegistryActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 本体元模型注册中心 API（定义/版本/激活/差异/影响分析）。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/ontology/registry")
public class OntologyRegistryController {

    private final OntologyRegistryActionPort port;

    @SaCheckPermission("system:config:list")
    @GetMapping
    public R<List<Map<String, Object>>> list(@RequestParam(required = false) String kind,
                                             @RequestParam(required = false) String code,
                                             @RequestParam(required = false) String status) {
        return R.ok(port.list(kind, code, status));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/{kind}/{code}/{version}")
    public R<Map<String, Object>> get(@PathVariable String kind, @PathVariable String code,
                                      @PathVariable String version) {
        return R.ok(port.get(kind, code, version));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/{kind}/{code}/{version}")
    public R<Map<String, Object>> register(@PathVariable String kind, @PathVariable String code,
                                           @PathVariable String version, @RequestBody Map<String, Object> payload) {
        return R.ok(port.register(kind, code, version, payload));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/{kind}/{code}/{version}/activate")
    public R<Map<String, Object>> activate(@PathVariable String kind, @PathVariable String code,
                                           @PathVariable String version) {
        return R.ok(port.activate(kind, code, version));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/{kind}/{code}/diff")
    public R<Map<String, Object>> diff(@PathVariable String kind, @PathVariable String code,
                                       @RequestParam String from, @RequestParam String to) {
        return R.ok(port.diff(kind, code, from, to));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/{kind}/{code}/impact")
    public R<Map<String, Object>> impact(@PathVariable String kind, @PathVariable String code) {
        return R.ok(port.impact(kind, code));
    }
}