package org.flowengine.hr.api.analysis;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.hr.application.analysis.service.DashboardService;
import org.flowengine.hr.application.analysis.vo.DashboardVo;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 驾驶舱接口（B4-T1，服务端聚合）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（ANALYSIS_VIEW='hr:analysis:view'，
 * 仅 hrAdmin/deptManager）；deptManager 本部门子树/成本 SALARY_VIEW 掩码在服务层承接
 * （DashboardServiceImpl），Controller 只挂查看码。显式 bean 名；只读聚合无入参。
 */
@Slf4j
@RestController("hrDashboardController")
@RequestMapping("/hr")
@RequiredArgsConstructor
public class HrDashboardController {

    private final DashboardService dashboardService;

    /** 驾驶舱全量聚合：7 卡片 + 结构/趋势/漏斗/分布/成本（一次请求全量出参） */
    @SaCheckPermission("hr:analysis:view")
    @GetMapping("/dashboard")
    public R<DashboardVo> dashboard() {
        return R.ok(dashboardService.summary());
    }
}
