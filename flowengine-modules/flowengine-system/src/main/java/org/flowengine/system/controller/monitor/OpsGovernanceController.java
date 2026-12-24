package org.flowengine.system.controller.monitor;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.OpsGovernanceActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 运维 Action 与 AI 诊断入口（传统页面与 Agent 共用）。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/monitor/ops")
public class OpsGovernanceController {

    private final OpsGovernanceActionPort opsActionPort;

    /** 只读诊断快照，供 AI 与运维页使用。 */
    @SaCheckPermission("monitor:online:list")
    @GetMapping("/diagnose")
    public R<Map<String, Object>> diagnose() {
        return R.ok(opsActionPort.diagnose());
    }

    /** 运维 Action 审计事件。 */
    @SaCheckPermission("monitor:online:list")
    @GetMapping("/events")
    public R<List<Map<String, Object>>> events() {
        return R.ok(opsActionPort.listAuditEvents());
    }

    /** 强退在线用户。 */
    @SaCheckPermission("monitor:online:forceLogout")
    @DeleteMapping("/online/{tokenId}")
    public R<Void> forceLogout(@PathVariable String tokenId) {
        opsActionPort.forceLogout(tokenId);
        return R.ok();
    }
}