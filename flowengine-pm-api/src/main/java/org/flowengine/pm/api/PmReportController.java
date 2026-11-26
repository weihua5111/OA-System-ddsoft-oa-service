package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.PmReportApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 报表接口（20261127-chenweihua，契约 05 §24）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/report")
public class PmReportController {

    private final PmReportApplicationService reportService;

    @SaCheckPermission("pm:report:query")
    @GetMapping("/project-dashboard")
    public R<Map<String, Object>> projectDashboard(@RequestParam String projectId) {
        Long id = PmIds.parse(projectId);
        if (id == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(reportService.projectDashboard(id));
    }

    @SaCheckPermission("pm:report:query")
    @GetMapping("/portfolio-dashboard")
    public R<Map<String, Object>> portfolioDashboard(@RequestParam(required = false) String programId) {
        return R.ok(reportService.portfolioDashboard(PmIds.parse(programId)));
    }

    @SaCheckPermission("pm:report:query")
    @GetMapping("/cfd")
    public R<List<Map<String, Object>>> cfd(@RequestParam String projectId,
                                            @RequestParam(required = false) String dateFrom,
                                            @RequestParam(required = false) String dateTo) {
        Long id = PmIds.parse(projectId);
        if (id == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(reportService.cfd(id, dateFrom, dateTo));
    }

    @SaCheckPermission("pm:report:query")
    @GetMapping("/cycle-time")
    public R<List<Map<String, Object>>> cycleTime(@RequestParam String projectId) {
        Long id = PmIds.parse(projectId);
        if (id == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(reportService.cycleTime(id));
    }

    @SaCheckPermission("pm:report:query")
    @GetMapping("/weekly")
    public R<Map<String, Object>> weekly(@RequestParam String projectId,
                                         @RequestParam(required = false) String weekStart) {
        Long id = PmIds.parse(projectId);
        if (id == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(reportService.weekly(id, weekStart));
    }

    @SaCheckPermission("pm:report:query")
    @GetMapping("/health-detail")
    public R<Map<String, Object>> healthDetail(@RequestParam String projectId) {
        Long id = PmIds.parse(projectId);
        if (id == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(reportService.healthDetail(id));
    }
}