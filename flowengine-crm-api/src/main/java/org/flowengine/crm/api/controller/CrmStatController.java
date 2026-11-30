package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.CrmEmployeePerformanceVO;
import org.flowengine.crm.api.vo.CrmCustomerStatVO;
import org.flowengine.crm.api.vo.CrmDashboardBundleVO;
import org.flowengine.crm.api.vo.CrmDashboardVO;
import org.flowengine.crm.api.vo.CrmForecastVO;
import org.flowengine.crm.api.vo.CrmFunnelVO;
import org.flowengine.crm.api.vo.CrmPerformanceVO;
import org.flowengine.crm.api.vo.CrmBizComprehensiveVO;
import org.flowengine.crm.api.vo.CrmBizGrowthVO;
import org.flowengine.crm.api.vo.CrmCommissionVO;
import org.flowengine.crm.api.vo.CrmDealRateVO;
import org.flowengine.crm.api.vo.CrmFinanceAnalysisVO;
import org.flowengine.crm.api.vo.CrmRankVO;
import org.flowengine.crm.api.vo.CrmReportVO;
import org.flowengine.crm.api.vo.CrmSummaryVO;
import org.flowengine.crm.application.service.CrmCommissionApplicationService;
import org.flowengine.crm.application.service.CrmEmployeePerformanceApplicationService;
import org.flowengine.crm.application.service.CrmReportApplicationService;
import org.flowengine.crm.application.service.CrmStatApplicationService;
import org.flowengine.crm.domain.query.CrmReportQuery;
import org.flowengine.crm.domain.query.CrmStatQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * CRM 统计接口。
 * Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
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

    private final CrmReportApplicationService reportService;

    /** 员工绩效聚合（BP-05） */
    private final CrmEmployeePerformanceApplicationService employeePerformanceService;

    /** 业绩提成聚合（BP-05a-2） */
    private final CrmCommissionApplicationService commissionService;

    /** 工作台概览 */
    @SaCheckPermission("crm:stat:view")
    @GetMapping("/dashboard")
    public R<CrmDashboardVO> dashboard() {
        return R.ok(statService.dashboard());
    }

    /**
     * 工作台统计聚合（概览 + 漏斗 + 排名 + 六条趋势一次返回）。
     * 仪表盘首屏原来发八个 stat 请求，同域并发排队；
     * 权限与其它 stat 端点一致，列表类数据（任务/逾期/跟进）口径不同，仍由各端点单独取。
     */
    @SaCheckPermission("crm:stat:view")
    @GetMapping("/dashboard-bundle")
    public R<CrmDashboardBundleVO> dashboardBundle(@RequestParam(required = false) LocalDate dateStart,
                                                    @RequestParam(required = false) LocalDate dateEnd,
                                                    @RequestParam(required = false) LocalDate trendStart,
                                                    @RequestParam(required = false) LocalDate trendEnd,
                                                    @RequestParam(required = false) String rankDimension,
                                                    @RequestParam(required = false) String rankGroupBy) {
        return R.ok(statService.dashboardBundle(dateStart, dateEnd, trendStart, trendEnd, rankDimension, rankGroupBy));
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

    /**
     * 通用报表。
     *
     * <p>：报表域 39 张报表页全部走这一个端点 ——
     * 逐张报表开一个端点会让接口层多出 39 个方法、前端也得跟着开 39 个请求，
     * 而报表之间的差别本来就只是「取哪张表、怎么分组、统计什么」。
     *
     * <p>取不到报表 key 或该报表尚未实现时返回明确错误，不返回空数据 ——
     * 空数组会被前端当成「这张报表没有数据」。
     */
    @SaCheckPermission("crm:stat:view")
    @GetMapping("/report")
    public R<CrmReportVO> report(CrmReportQuery query) {
        return R.ok(reportService.report(query));
    }

    /**
     * 客户成交率分析。
     *
     * <p>：原型《客户成交率分析》是 1~12 月的堆叠面积图
     * （首次成交率% / 续约率% / 流失率%），原先页面只有静态示例数据。
     */
    @SaCheckPermission("crm:stat:view")
    @GetMapping("/deal-rate")
    public R<List<CrmDealRateVO>> dealRate(@RequestParam(required = false) Integer year,
                                            @RequestParam(required = false) Long deptId,
                                            @RequestParam(required = false) Long ownerId) {
        return R.ok(statService.dealRate(year, deptId, ownerId));
    }

    /**
     * 员工绩效（原型《员工绩效》20 列）。
     *
     * <p>：原先这一页是拿销售排名端点的三个口径在前端拼的，
     * 20 列里只填得出 6 列，其余永远显示「—」。这里一次给全。
     */
    @SaCheckPermission("crm:stat:view")
    @GetMapping("/employee-performance")
    public R<List<CrmEmployeePerformanceVO>> employeePerformance(CrmStatQuery query) {
        return R.ok(employeePerformanceService.employeePerformance(query));
    }

    /**
     * 业绩提成（原型《业绩提成》8 列）。
     *
     * <p>：原先这一页只能拿到成交订单与成交金额，
     * 回款金额与提成合计永远显示「—」。这里一次给全。
     *
     * <p>行粒度 = 人 × 月，所以返回的是列表而不是分页对象；
     * 前端按月份筛选时把月份转成 dateStart / dateEnd 传进来。
     */
    @SaCheckPermission("crm:stat:view")
    @GetMapping("/commission")
    public R<List<CrmCommissionVO>> commission(CrmStatQuery query) {
        return R.ok(commissionService.commission(query));
    }

    /**
     * 业务综合统计（按月 + 按指标）。
     *
     * <p>：指标下拉九项（跟进次数 / 跟进客户数 / 成交订单 / 成交金额 /
     * 成交产品总数 / 销售成本 / 销售利润 / 退款总额 / 回款总额）。
     */
    @SaCheckPermission("crm:stat:view")
    @GetMapping("/biz-comprehensive")
    public R<List<CrmBizComprehensiveVO>> bizComprehensive(@RequestParam(required = false) String metric,
                                                            @RequestParam(required = false) LocalDate dateStart,
                                                            @RequestParam(required = false) LocalDate dateEnd,
                                                            @RequestParam(required = false) Long deptId,
                                                            @RequestParam(required = false) Long ownerId) {
        return R.ok(statService.bizComprehensive(metric, dateStart, dateEnd, deptId, ownerId));
    }

    /**
     * 财务数据分析（按年 × 按月，成交金额 / 销售成本 / 销售利润三系列）。
     *
     * <p>：原型《财务数据分析》此前是静态示例数据（BP-13 未覆盖），
     * 口径与《业务综合统计》的三个金额指标同源。
     */
    @SaCheckPermission("crm:stat:view")
    @GetMapping("/finance-analysis")
    public R<List<CrmFinanceAnalysisVO>> financeAnalysis(@RequestParam(required = false) Integer year,
                                                          @RequestParam(required = false) Long deptId,
                                                          @RequestParam(required = false) Long ownerId) {
        return R.ok(statService.financeAnalysis(year, deptId, ownerId));
    }

    /**
     * 业务增长统计（按年 + 按月 + 按指标）。
     *
     * <p>：指标下拉八项，增长率口径有同比（yoy）与环比（mom）两种。
     */
    @SaCheckPermission("crm:stat:view")
    @GetMapping("/biz-growth")
    public R<List<CrmBizGrowthVO>> bizGrowth(@RequestParam(required = false) String metric,
                                              @RequestParam(required = false) String rateType,
                                              @RequestParam(required = false) List<Integer> years,
                                              @RequestParam(required = false) Long deptId,
                                              @RequestParam(required = false) Long ownerId) {
        return R.ok(statService.bizGrowth(metric, rateType, years, deptId, ownerId));
    }
}
