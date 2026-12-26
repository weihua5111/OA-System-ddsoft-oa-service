package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.DashboardOverview;
import org.flowengine.audit.application.service.AuditDashboardAppService;
import org.flowengine.audit.domain.model.entity.AuditOperationLog;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 内控驾驶舱接口。
 */
@RestController
@RequestMapping("/audit/v1/dashboard")
@RequiredArgsConstructor
public class AuditDashboardController {

    private final AuditDashboardAppService dashboardAppService;

    @SaCheckPermission("audit:dashboard:query")
    @GetMapping("/overview")
    public R<DashboardOverview> overview() {
        return R.ok(dashboardAppService.overview());
    }

    @SaCheckPermission("audit:dashboard:query")
    @GetMapping("/logs")
    public R<PageData<AuditOperationLog>> logs(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(dashboardAppService.operationLogs(pageNum, pageSize));
    }
}