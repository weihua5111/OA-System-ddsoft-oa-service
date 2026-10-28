package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.CrmCustomerStatVO;
import org.flowengine.crm.api.vo.CrmDashboardVO;
import org.flowengine.crm.api.vo.CrmForecastVO;
import org.flowengine.crm.api.vo.CrmFunnelVO;
import org.flowengine.crm.api.vo.CrmPerformanceVO;
import org.flowengine.crm.api.vo.CrmRankVO;
import org.flowengine.crm.api.vo.CrmSummaryVO;
import org.flowengine.crm.application.service.CrmStatApplicationService;
import org.flowengine.crm.domain.query.CrmStatQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CRM 统计接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 *
 * <p>七个端点都是只读聚合，权限码统一为 {@code crm:stat:view} ——
 * 统计是全模块唯一一个「一个权限码覆盖一组接口」的地方：
 * 报表页要的是「能不能看报表」这一件事，按资源拆成七个权限码只会让配置的人无从下手。
 */
@Slf4j
@RestController("crmStatController")
@RequestMapping("/crm/stat")
@RequiredArgsConstructor
public class CrmStatController {

    private final CrmStatApplicationService statService;

    /** 工作台概览 */
    @SaCheckPermission("crm:stat:view")
    @GetMapping("/dashboard")
    public R<CrmDashboardVO> dashboard() {
        return R.ok(statService.dashboard());
    }

    /** 销售漏斗 */
    @SaCheckPermission("crm:stat:view")
    @GetMapping("/funnel")
    public R<List<CrmFunnelVO>> funnel(CrmStatQuery query) {
        return R.ok(statService.funnel(query));
    }

    /** 销售预测 */
    @SaCheckPermission("crm:stat:view")
    @GetMapping("/forecast")
    public R<List<CrmForecastVO>> forecast(CrmStatQuery query) {
        return R.ok(statService.forecast(query));
    }

    /** 业绩完成度 */
    @SaCheckPermission("crm:stat:view")
    @GetMapping("/performance")
    public R<List<CrmPerformanceVO>> performance(CrmStatQuery query) {
        return R.ok(statService.performance(query));
    }

    /** 销售排名 */
    @SaCheckPermission("crm:stat:view")
    @GetMapping("/rank")
    public R<List<CrmRankVO>> rank(CrmStatQuery query) {
        return R.ok(statService.rank(query));
    }

    /** 客户数据分析 */
    @SaCheckPermission("crm:stat:view")
    @GetMapping("/customer")
    public R<List<CrmCustomerStatVO>> customer(CrmStatQuery query) {
        return R.ok(statService.customerStat(query));
    }

    /** 综合数据统计 */
    @SaCheckPermission("crm:stat:view")
    @GetMapping("/summary")
    public R<CrmSummaryVO> summary() {
        return R.ok(statService.summary());
    }
}
