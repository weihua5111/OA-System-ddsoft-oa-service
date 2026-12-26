package org.flowengine.system.controller.system;

import java.util.List;
import java.util.Map;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.AiGovernanceLedgerActionPort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * AI 治理台账 API：接入域登记与 FDE 场景台账的人工维护入口。
 * 20261226-chenweihua：读取复用 ai:overview:list，写入分别要求 ai:registry:edit / ai:fde:edit。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/ai/governance")
public class AiGovernanceLedgerController {

    private final AiGovernanceLedgerActionPort port;

    @SaCheckPermission("ai:overview:list")
    @GetMapping("/domains")
    public R<List<Map<String, Object>>> domains(@RequestParam(required = false) String stage,
                                                @RequestParam(required = false) String keyword) {
        return R.ok(port.listRegistries(stage, keyword));
    }

    @SaCheckPermission("ai:registry:edit")
    @PostMapping("/domains")
    public R<Map<String, Object>> createDomain(@RequestBody Map<String, Object> body) {
        return R.ok(port.createRegistry(body));
    }

    @SaCheckPermission("ai:registry:edit")
    @PutMapping("/domains/{domainCode}")
    public R<Map<String, Object>> updateDomain(@PathVariable String domainCode, @RequestBody Map<String, Object> body) {
        return R.ok(port.updateRegistry(domainCode, body));
    }

    @SaCheckPermission("ai:overview:list")
    @GetMapping("/scenes")
    public R<List<Map<String, Object>>> scenes(@RequestParam(required = false) String domainCode,
                                               @RequestParam(required = false) String stage,
                                               @RequestParam(required = false) String keyword) {
        return R.ok(port.listScenes(domainCode, stage, keyword));
    }

    @SaCheckPermission("ai:fde:edit")
    @PostMapping("/scenes")
    public R<Map<String, Object>> createScene(@RequestBody Map<String, Object> body) {
        return R.ok(port.createScene(body));
    }

    @SaCheckPermission("ai:fde:edit")
    @PutMapping("/scenes/{sceneCode}")
    public R<Map<String, Object>> updateScene(@PathVariable String sceneCode, @RequestBody Map<String, Object> body) {
        return R.ok(port.updateScene(sceneCode, body));
    }
}
