package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.SysD8KnowledgeGovernance;
import org.flowengine.system.service.D8KnowledgeActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** D8 知识治理 API：摘要草稿、来源登记、过期标记与权限内检索。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d8/knowledge")
public class D8KnowledgeGovernanceController {

    private final D8KnowledgeActionPort port;

    @SaCheckPermission("ai:knowledge:list")
    @GetMapping("/list")
    public R<List<SysD8KnowledgeGovernance>> list(@RequestParam(required = false) String knowledgeType,
                                                  @RequestParam(required = false) String status,
                                                  @RequestParam(required = false) String keyword) {
        return R.ok(port.query(knowledgeType, status, keyword));
    }

    @SaCheckPermission("ai:knowledge:add")
    @PostMapping("/draft")
    public R<Map<String, Object>> draft(@RequestBody Map<String, Object> body) {
        return R.ok(port.draft(str(body.get("knowledgeType")), str(body.get("sourceId")),
                str(body.get("title")), str(body.get("aiSummary")), str(body.get("requestKey"))));
    }

    @SaCheckPermission("ai:knowledge:add")
    @PostMapping("/register")
    public R<Map<String, Object>> register(@RequestBody Map<String, Object> body) {
        return R.ok(port.register(str(body.get("knowledgeType")), str(body.get("sourceId")),
                str(body.get("sourceVersion")), str(body.get("visibility")), str(body.get("sourceTrace")),
                str(body.get("requestKey"))));
    }

    @SaCheckPermission("ai:knowledge:edit")
    @PostMapping("/{id}/expire")
    public R<Map<String, Object>> expire(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(port.expire(id, str(body.get("reason")), str(body.get("requestKey"))));
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
