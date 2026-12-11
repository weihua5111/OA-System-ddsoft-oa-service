package org.flowengine.workflow.infrastructure.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.workflow.domain.model.report.WorkflowReportQuery;

import java.util.List;
import java.util.Map;

/**
 * 审批业务报表聚合查询 Mapper（只读）。
 *
 * <p>：新增「业务报表」页面的数据来源。与
 * {@code WorkflowStatisticsController} 的旧统计、{@code flowengine-bi} 的
 * {@code BiWorkflowStatMapper} 完全隔离，不改动它们的任何口径与 SQL。</p>
 *
 * <p><b>为什么用 XML 而不是 @Select 注解</b>：报表要按流程/分类/部门/发起人多条件
 * 动态拼装，且每条 SQL 都要复用同一段 FROM/JOIN 与 WHERE；注解式 SQL 只能靠字符串拼接，
 * 一旦条件组合变化就极易出现漏空格、漏 AND 之类的静默错误。XML 的
 * {@code <sql>/<include>} 能让「口径只有一份」。</p>
 *
 * <p><b>返回类型统一为 Map</b>：报表是只读聚合，列名即前端契约；为每组查询单独建 PO
 * 只是把列名抄第二遍，反而增加「SQL 改了 PO 没改」的漂移风险。SQL 里所有别名都用
 * 双引号包裹，防止 PostgreSQL 把 camelCase 折叠成小写导致取值落空。</p>
 */
@Mapper
public interface WorkflowReportMapper {

    /**
     * KPI 汇总：发起量、办结量、超时办结量、平均办结时长（小时）。
     *
     * @return 单行 {"startedCount", "completedCount", "timeoutCompleted", "avgHours"}
     */
    Map<String, Object> selectSummary(@Param("q") WorkflowReportQuery q);

    /**
     * 当前积压：未办结实例数（status IN (1,2)），不受时间区间限制。
     *
     * <p>报表页的「当前待办积压」是「此刻有多少在途」，与所选时间段无关；
     * 但仍受流程/分类/部门筛选约束，便于定位积压集中在哪个范围。</p>
     */
    long selectBacklog(@Param("q") WorkflowReportQuery q);

    /**
     * 发起/办结趋势，按 q.granularity（day/week/month）分组。
     *
     * @return 每行 {"date", "started", "completed", "avgHours"}
     */
    List<Map<String, Object>> selectTrend(@Param("q") WorkflowReportQuery q);

    /**
     * 按流程维度统计 Top N。
     *
     * @return 每行 {"procKey", "procName", "started", "completed", "avgHours", "timeoutRate"}
     */
    List<Map<String, Object>> selectByCategory(@Param("q") WorkflowReportQuery q);

    /**
     * 按发起人所属部门统计 Top N。
     *
     * @return 每行 {"deptId", "deptName", "started", "completed", "completionRate", "avgHours"}
     */
    List<Map<String, Object>> selectByDept(@Param("q") WorkflowReportQuery q);

    /**
     * 办结时长分桶（&lt;2h / 2-8h / 8-24h / 1-3d / &gt;3d）。
     *
     * @return 单行 {"lt2h", "h2to8", "h8to24", "d1to3", "gt3d"}
     */
    Map<String, Object> selectDurationDistribution(@Param("q") WorkflowReportQuery q);

    /**
     * 报表明细分页。
     */
    List<Map<String, Object>> selectInstances(@Param("q") WorkflowReportQuery q);

    /**
     * 报表明细总数（与 {@link #selectInstances} 条件一致）。
     */
    long countInstances(@Param("q") WorkflowReportQuery q);

    /**
     * 导出用明细：不分页，由调用方通过 q.limit 控制上限。
     */
    List<Map<String, Object>> selectForExport(@Param("q") WorkflowReportQuery q);
}
