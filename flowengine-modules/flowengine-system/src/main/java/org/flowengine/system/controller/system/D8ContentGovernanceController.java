package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.SysD8ContentGovernance;
import org.flowengine.system.service.D8ContentActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** D8 内容中心治理 API：文章/栏目/轮播/公告草稿与人工审核。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d8/content")
public class D8ContentGovernanceController {

    private final D8ContentActionPort port;

    @SaCheckPermission("system:notice:query")
    @GetMapping("/list")
    public R<List<SysD8ContentGovernance>> list(@RequestParam(required = false) String contentType,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(required = false) String columnCode) {
        return R.ok(port.query(contentType, status, columnCode));
    }

    @SaCheckPermission("system:notice:add")
    @PostMapping("/draft")
    public R<Map<String, Object>> draft(@RequestBody Map<String, Object> body) {
        return R.ok(port.draft(str(body.get("contentType")), str(body.get("title")), str(body.get("summary")),
                str(body.get("tags")), str(body.get("columnCode")), str(body.get("requestKey")),
                Boolean.TRUE.equals(body.get("aiOriginated"))));
    }

    @SaCheckPermission(value = {"carousel:manage", "system:notice:edit"}, mode = SaMode.OR)
    @PostMapping("/{id}/review")
    public R<Map<String, Object>> review(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(port.review(id, str(body.get("decision")), str(body.get("auditNote")),
                Boolean.TRUE.equals(body.get("aiOriginated"))));
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
