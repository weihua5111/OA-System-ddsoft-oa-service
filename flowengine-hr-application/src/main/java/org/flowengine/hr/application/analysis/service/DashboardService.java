package org.flowengine.hr.application.analysis.service;

import org.flowengine.hr.application.analysis.vo.DashboardVo;

/**
 * 驾驶舱聚合应用服务接口（B4-T1）。
 * 20261117-chenweihua：服务端聚合替代前端客户端聚合（突破 500 行页界，企业级正确性）；
 * 权限门 hr:analysis:view 由 Controller @SaCheckPermission 拦截，deptManager 本部门子树
 * 与成本 SALARY_VIEW 掩码在服务层承接（AnalysisScope/HrPermissionGate）。
 */
public interface DashboardService {

    /** 驾驶舱全量聚合：7 卡片 + 结构/趋势/漏斗/分布/成本图表数据（一次请求全量出参） */
    DashboardVo summary();
}
