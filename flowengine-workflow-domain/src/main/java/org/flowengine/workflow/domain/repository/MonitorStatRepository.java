package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.MonitorStat;
import org.flowengine.workflow.domain.model.value.WorkflowPageResult;

import java.util.List;

/**
 * 流程监控统计仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_monitor_stat 表的查询操作，应用层通过此接口访问监控统计，不直接依赖 Mapper/PO。
 * 查询条件（LambdaQueryWrapper 里的 eq/ge/le/orderBy）全部下沉到 infrastructure 侧的适配器。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface MonitorStatRepository {

    /**
     * 分页查询监控统计（返回列表与总数）。
     * <p>
     * 等价替换原 ProcessMonitorStatService.queryPage / queryPageResult 的 Wrapper + selectPage：
     * procDefKey / statDate 精确匹配，startDate/endDate 为 stat_date 的 ge/le 区间，
     * 按 {@code stat_date DESC} 排序。
     *
     * @param procDefKey 流程定义Key（精确，可空）
     * @param statDate   统计日期（精确，可空）
     * @param startDate  起始日期（可空）
     * @param endDate    结束日期（可空）
     * @param pageNum    页码
     * @param pageSize   每页数量
     * @return 分页结果（rows 为命中的统计列表，total 为总记录数）
     */
    WorkflowPageResult<MonitorStat> queryPage(String procDefKey, String statDate, String startDate,
                                              String endDate, int pageNum, int pageSize);

    /**
     * 根据统计日期查询。
     * <p>
     * 等价替换原 {@code MonitorStatMapper.selectByStatDate} 自定义 SQL 原样转发。
     *
     * @param statDate 统计日期
     * @return 命中的统计列表，未命中时返回空列表
     */
    List<MonitorStat> findByStatDate(String statDate);

    /**
     * 根据流程定义Key查询。
     * <p>
     * 等价替换原 {@code MonitorStatMapper.selectByProcDefKey} 自定义 SQL 原样转发。
     *
     * @param procDefKey 流程定义Key
     * @return 命中的统计列表，未命中时返回空列表
     */
    List<MonitorStat> findByProcDefKey(String procDefKey);

    /**
     * 根据日期范围查询。
     * <p>
     * 等价替换原 {@code MonitorStatMapper.selectByDateRange} 自定义 SQL 原样转发。
     *
     * @param startDate 起始日期
     * @param endDate   结束日期
     * @return 命中的统计列表，未命中时返回空列表
     */
    List<MonitorStat> findByDateRange(String startDate, String endDate);
}
