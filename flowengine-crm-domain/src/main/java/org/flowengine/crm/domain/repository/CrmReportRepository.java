package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.query.CrmReportQuery;
import org.flowengine.crm.domain.report.CrmReportData;

/**
 * 通用报表仓储端口。
 *
 * <p>20261030-chenweihua：报表域有 39 张报表页，全部走同一个端点
 * （{@code GET /crm/stat/report}），差别只在「取哪张表、怎么分组、统计什么」。
 * 把它们做成 39 个方法会让接口层多出 39 个端点，前端也得跟着开 39 个请求，
 * 所以这里只留一个端口方法，口径差异全部收敛在实现内部。
 *
 * <p><b>为什么单独开一个端口</b>：报表的取数逻辑本身就是业务口径
 * （成交额只算已通过审批的订单、漏斗按阶段分组、排名按人分组），
 * 混进各实体的仓储会让那些仓储同时背上分页口径与统计口径。
 *
 * <p><b>取不到这个 report key 时抛异常</b>，不返回空数据 ——
 * 返回空数组会被前端当成「这张报表没有数据」，把「报表没实现」伪装成「业务没数据」。
 */
public interface CrmReportRepository {

    /**
     * 取一张报表。
     *
     * @param query 报表 key 与筛选条件
     * @return 报表结果（列 / 行 / 总条数 / 统计条 / 图表系列）
     */
    CrmReportData selectReport(CrmReportQuery query);
}
