package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.SysD8CommunityGovernance;
import org.flowengine.system.service.D8CommunityActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** D8 社区治理 API：内容审核、申诉与积分审计。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d8/community")
public class D8CommunityGovernanceController {

    private final D8CommunityActionPort port;

    @SaCheckPermission("community:group:query")
    @GetMapping("/list")
    public R<List<SysD8CommunityGovernance>> list(@RequestParam(required = false) String subjectType,
                                                  @RequestParam(required = false) String status) {
        return R.ok(port.query(subjectType, status));
    }

    @SaCheckPermission("community:group:add")
    @PostMapping("/moderate")
    public R<Map<String, Object>> moderate(@RequestBody Map<String, Object> body) {
        return R.ok(port.moderate(str(body.get("subjectType")), num(body.get("subjectId")),
                str(body.get("decision")), str(body.get("reason")), str(body.get("requestKey"))));
    }

    @SaCheckPermission("community:group:query")
    @PostMapping("/appeal")
    public R<Map<String, Object>> appeal(@RequestBody Map<String, Object> body) {
        return R.ok(port.appeal(num(body.get("subjectId")), str(body.get("reason")), str(body.get("requestKey"))));
    }

    @SaCheckPermission("community:vote:add")
    @PostMapping("/points")
    public R<Map<String, Object>> points(@RequestBody Map<String, Object> body) {
        return R.ok(port.adjustPoints(num(body.get("actorId")), intVal(body.get("pointsDelta")),
                str(body.get("reason")), str(body.get("requestKey"))));
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Long num(Object value) {
        return value == null ? null : Long.valueOf(String.valueOf(value));
    }

    private int intVal(Object value) {
        return value == null ? 0 : Integer.parseInt(String.valueOf(value));
    }
}
