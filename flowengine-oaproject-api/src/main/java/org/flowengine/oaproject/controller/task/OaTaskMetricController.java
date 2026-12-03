package org.flowengine.oaproject.controller.task;

import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.service.OaTaskMetricService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 任务度量报表（P2-10）
 *
 */
@RestController
@RequestMapping("/oa/task/metric")
@SaCheckLogin
public class OaTaskMetricController extends OaTaskBaseController {

    private final OaTaskMetricService metricService;

    public OaTaskMetricController(OaTaskMetricService metricService) {
        this.metricService = metricService;
    }

    @GetMapping("/burndown")
    public R<?> burndown(@RequestParam(required = false) Long projectId,
                         @RequestParam(defaultValue = "30") Integer days) {
        return R.ok(metricService.burndown(projectId, days));
    }

    @GetMapping("/cumulative-flow")
    public R<?> cumulativeFlow(@RequestParam(required = false) Long projectId,
                               @RequestParam(defaultValue = "30") Integer days) {
        return R.ok(metricService.cumulativeFlow(projectId, days));
    }

    @GetMapping("/cycle-time")
    public R<?> cycleTime(@RequestParam(required = false) Long projectId) {
        return R.ok(metricService.cycleTime(projectId));
    }

    @GetMapping("/overdue-distribution")
    public R<?> overdueDistribution(@RequestParam(required = false) Long projectId) {
        return R.ok(metricService.overdueDistribution(projectId));
    }
}