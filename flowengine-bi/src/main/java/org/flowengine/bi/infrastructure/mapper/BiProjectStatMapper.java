package org.flowengine.bi.infrastructure.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * BI项目统计Mapper接口
 * <p>
 * ⚠️ 约束：所有方法必须显式指定列名，禁止 SELECT *
 * <p>
 * 列白名单说明：
 * <ul>
 *   <li>oa_project 表仅使用的列：id, project_name, leader_name, status,
 *       progress, dept_id, end_time, create_time, del_flag</li>
 *   <li>sys_dept 表仅使用的列：dept_id, dept_name, del_flag, parent_id</li>
 *   <li>所有聚合查询仅返回统计所需列，不返回项目详情、描述等业务字段</li>
 * </ul>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface BiProjectStatMapper {

    /**
     * 查询项目总数
     * ⚠️ 显式列名约束：COUNT(*)
     *
     * @return 项目总数
     */
    @Select("SELECT COUNT(*) AS count FROM oa_project WHERE del_flag = '0'")
    Long selectProjectTotalCount();

    /**
     * 按状态查询项目数量
     * ⚠️ 显式列名约束：仅 status, count 两列
     * <p>返回列：[status, count]
     *
     * @return 状态-数量映射列表
     */
    @Select("SELECT status AS status, COUNT(*) AS count FROM oa_project WHERE del_flag = '0' GROUP BY status")
    List<Map<String, Object>> selectProjectCountByStatus();

    /**
     * 查询延期项目数量
     * ⚠️ 显式列名约束：COUNT(*)
     * <p>延期状态：status = 4
     *
     * @return 延期项目数
     */
    @Select("SELECT COUNT(*) AS count FROM oa_project WHERE del_flag = '0' AND status = 4")
    Long selectDelayedProjectCount();

    /**
     * 查询已完成项目数量
     * ⚠️ 显式列名约束：COUNT(*)
     * <p>已完成状态：status = 5
     *
     * @return 已完成项目数
     */
    @Select("SELECT COUNT(*) AS count FROM oa_project WHERE del_flag = '0' AND status = 5")
    Long selectCompletedProjectCount();

    /**
     * 按部门查询项目数量（Top10）
     * ⚠️ 显式列名约束：仅 deptId, deptName, count 三列
     * <p>返回列：[deptId, deptName, count]
     * <p>关联表：sys_dept（左联），仅取有效部门（parent_id != 0）
     *
     * @return 部门-项目数量映射列表（按数量降序，最多10条）
     */
    @Select("""
        SELECT
            d.dept_id AS deptId,
            d.dept_name AS deptName,
            COUNT(p.id) AS count
        FROM sys_dept d
        LEFT JOIN oa_project p ON d.dept_id = p.dept_id AND p.del_flag = '0'
        WHERE d.del_flag = '0' AND d.parent_id != 0
        GROUP BY d.dept_id, d.dept_name
        ORDER BY count DESC
        LIMIT 10
        """)
    List<Map<String, Object>> selectProjectCountByDept();

    /**
     * 查询项目趋势数据（按月，近12个月）
     * ⚠️ 显式列名约束：仅 date, count 两列
     * <p>返回列：[date（YYYY-MM格式）, count]
     *
     * @return 月度项目创建数量趋势列表
     */
    @Select("""
        SELECT
            TO_CHAR(create_time, 'YYYY-MM') AS date,
            COUNT(*) AS count
        FROM oa_project
        WHERE del_flag = '0' AND create_time >= CURRENT_DATE - INTERVAL '12 months'
        GROUP BY TO_CHAR(create_time, 'YYYY-MM')
        ORDER BY date
        """)
    List<Map<String, Object>> selectProjectTrendByMonth();

    /**
     * 查询项目趋势数据（按日，近30天）
     * ⚠️ 显式列名约束：仅 date, count 两列
     * <p>返回列：[date（YYYY-MM-DD格式）, count]
     *
     * @return 日度项目创建数量趋势列表
     */
    List<Map<String, Object>> selectProjectTrendByDay();

    /**
     * 查询项目趋势数据（按年，近5年）
     * ⚠️ 显式列名约束：仅 date, count 两列
     * <p>返回列：[date（YYYY格式）, count]
     *
     * @return 年度项目创建数量趋势列表
     */
    List<Map<String, Object>> selectProjectTrendByYear();

    /**
     * 查询项目排名（按完成率，Top20）
     * ⚠️ 显式列名约束：仅 projectId, projectName, leaderName, completionRate, delayedDays 五列
     * <p>返回列：[projectId, projectName, leaderName, completionRate, delayedDays]
     * <p>completionRate：直接使用 oa_project.progress 字段（0-100整数）
     * <p>delayedDays：使用 end_time 与当前时间差计算（仅在超期时有意义）
     *
     * @return 项目排名列表（按完成率降序）
     */
    @Select("""
        SELECT
            p.id AS projectId,
            p.project_name AS projectName,
            p.leader_name AS leaderName,
            p.progress AS completionRate,
            GREATEST(0, EXTRACT(DAY FROM NOW() - p.end_time))::INTEGER AS delayedDays
        FROM oa_project p
        WHERE p.del_flag = '0'
        ORDER BY p.progress DESC, p.end_time ASC
        LIMIT 20
        """)
    List<Map<String, Object>> selectProjectRanking();
}
