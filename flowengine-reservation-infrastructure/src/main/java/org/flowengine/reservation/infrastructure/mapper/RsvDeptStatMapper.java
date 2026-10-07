package org.flowengine.reservation.infrastructure.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.reservation.domain.valueobject.DeptStatRow;

import java.time.LocalDate;
import java.util.List;

/**
 * 部门统计只读 Mapper。
 * 20261007-chenweihua：P3-21。独立成一个 Mapper 而不是挂到 {@code FeRsvOrderMapper} 上，
 * 是因为后者的约定是「只继承 BaseMapper、不写任何 SQL」——那条约定保证了
 * 「del_flag 在哪里过滤」只有仓储实现一处答案。聚合 SQL 天然要写，故另开一个只读 Mapper，
 * 让它与写路径彻底分开，也便于将来把统计挪到只读库。
 *
 * <p><b>口径</b>：
 * <ul>
 *   <li>total（预约量）不含 cancelled/rejected/expired —— 运营看部门台账时，
 *       「预约量」若把取消单算进去会让部门被质疑虚报；取消率另有 cancelled 列可自行计算；</li>
 *   <li>日期取 {@code COALESCE(slot_date, create_time::date)}：号源类与大部分预约都有 slot_date，
 *       而个别按天不定时刻的形态可能为空，回落创建日期比直接丢弃这行更符合直觉；</li>
 *   <li>评分取子查询里的每单均分再求部门均分，避免一单多评（服务+受约人各一条）时
 *       把这条单的权重放大成两倍。</li>
 * </ul>
 */
public interface RsvDeptStatMapper {

    /**
     * 按部门聚合。
     *
     * @param from    起始日期（含），可空
     * @param to      结束日期（含），可空
     * @param bizForm 业务形态，可空
     * @param deptIds 可见部门集合，为空表示不限
     * @return 聚合行列表
     */
    @Select("<script>"
        + "SELECT COALESCE(o.applicant_dept_id, 0) AS dept_id, "
        + "       d.dept_name AS dept_name, "
        + "       COUNT(DISTINCT o.id) FILTER (WHERE o.status NOT IN "
        + "           ('cancelled', 'rejected', 'expired')) AS total, "
        + "       COUNT(DISTINCT o.id) FILTER (WHERE o.status = 'completed') AS completed, "
        + "       COUNT(DISTINCT o.id) FILTER (WHERE o.status IN "
        + "           ('cancelled', 'rejected', 'expired')) AS cancelled, "
        + "       COUNT(DISTINCT o.id) FILTER (WHERE o.status = 'noshow') AS noshow, "
        + "       AVG(rev.score) AS avg_score "
        + "FROM fe_rsv_order o "
        + "LEFT JOIN sys_dept d ON d.dept_id = o.applicant_dept_id AND d.del_flag = '0' "
        + "LEFT JOIN (SELECT order_id, AVG(overall_score) AS score FROM fe_rsv_order_review "
        + "           WHERE del_flag = '0' GROUP BY order_id) rev ON rev.order_id = o.id "
        + "WHERE o.del_flag = '0' "
        + "<if test='from != null'>AND COALESCE(o.slot_date, o.create_time::date) &gt;= #{from} </if>"
        + "<if test='to != null'>AND COALESCE(o.slot_date, o.create_time::date) &lt;= #{to} </if>"
        + "<if test='bizForm != null and bizForm != \"\"'>AND o.biz_form = #{bizForm} </if>"
        + "<if test='deptIds != null and deptIds.size() &gt; 0'>AND o.applicant_dept_id IN "
        + "<foreach collection='deptIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> </if>"
        + "GROUP BY COALESCE(o.applicant_dept_id, 0), d.dept_name "
        + "ORDER BY total DESC, dept_id ASC"
        + "</script>")
    List<DeptStatRow> aggregateDeptStat(@Param("from") LocalDate from, @Param("to") LocalDate to,
                                        @Param("bizForm") String bizForm,
                                        @Param("deptIds") List<Long> deptIds);
}
