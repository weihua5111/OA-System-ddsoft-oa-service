package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.report.WorkflowReportQuery;

import java.util.List;
import java.util.Map;

/**
 * 审批业务报表聚合查询仓储接口（domain 端口，只读）。
 *
 * <p>AD-002 第七批（WorkflowReportApplicationService 注入端口化）新增：
 * 把应用服务对 infrastructure {@code WorkflowReportMapper} 的依赖收敛为领域语义。
 * 按绞杀者范式<b>只放当前真正被调用的方法</b>（9 个聚合查询）。
 *
 * <p><b>返回类型统一为 Map</b>：报表是只读聚合，列名即前端契约，
 * 口径全部落在 Mapper XML 的 SQL 里（双引号别名防 PostgreSQL 折叠），
 * 本端口不做任何加工，返回值原样透传。
 *
 * <p>与 {@code WorkflowStatisticsGateway}（旧统计接口）刻意分立，互不影响。
 */
public interface WorkflowReportRepository {

    /**
     * KPI 汇总：发起量、办结量、超时办结量、平均办结时长（小时）。
     *
     * @param q 查询条件（左闭右开区间 + 数据权限条件）
     * @return 单行 {"startedCount", "completedCount", "timeoutCompleted", "avgHours"}；无数据返回 null
     */
    Map<String, Object> selectSummary(WorkflowReportQuery q);

    /**
     * 当前积压：未办结实例数，不受时间区间限制（仍受流程/分类/部门筛选约束）。
     *
     * @param q 查询条件
     * @return 积压实例数
     */
    long selectBacklog(WorkflowReportQuery q);

    /**
     * 发起/办结趋势，按 q.granularity（day/week/month）分组。
     *
     * @param q 查询条件
     * @return 每行 {"date", "started", "completed", "avgHours"}
     */
    List<Map<String, Object>> selectTrend(WorkflowReportQuery q);

    /**
     * 按流程维度统计 Top N（发起量降序，条数由 q.limit 控制）。
     *
     * @param q 查询条件
     * @return 每行 {"procKey", "procName", "started", "completed", "avgHours", "timeoutRate"}
     */
    List<Map<String, Object>> selectByCategory(WorkflowReportQuery q);

    /**
     * 按发起人所属部门统计 Top N（发起量降序，条数由 q.limit 控制）。
     *
     * @param q 查询条件
     * @return 每行 {"deptId", "deptName", "started", "completed", "completionRate", "avgHours"}
     */
    List<Map<String, Object>> selectByDept(WorkflowReportQuery q);

    /**
     * 办结时长分桶（&lt;2h / 2-8h / 8-24h / 1-3d / &gt;3d）。
     *
     * @param q 查询条件
     * @return 单行 {"lt2h", "h2to8", "h8to24", "d1to3", "gt3d"}；无数据返回 null
     */
    Map<String, Object> selectDurationDistribution(WorkflowReportQuery q);

    /**
     * 报表明细分页（偏移/页大小/排序由 q.offset/q.size/q.sortField/q.sortOrder 承载，
     * 排序字段白名单归一由调用方完成）。
     *
     * @param q 查询条件
     * @return 明细行列表
     */
    List<Map<String, Object>> selectInstances(WorkflowReportQuery q);

    /**
     * 报表明细总数（与 {@link #selectInstances} 条件一致）。
     *
     * @param q 查询条件
     * @return 明细总数
     */
    long countInstances(WorkflowReportQuery q);

    /**
     * 导出用明细：不分页，由调用方通过 q.limit 控制上限。
     *
     * @param q 查询条件
     * @return 明细行列表
     */
    List<Map<String, Object>> selectForExport(WorkflowReportQuery q);
}