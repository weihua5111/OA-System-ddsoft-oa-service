package org.flowengine.bi.infrastructure.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * BI任务统计Mapper接口
 * <p>
 * ⚠️ 约束：所有方法必须显式指定列名，禁止 SELECT *
 * <p>
 * 列白名单说明：
 * <ul>
 *   <li>oa_task 表仅使用的列：id, status, priority, executor_id, executor_name,
 *       executor_dept_id, create_time, finish_date, deadline, del_flag</li>
 *   <li>sys_dept 表仅使用的列：dept_id, dept_name, del_flag, parent_id</li>
 *   <li>所有聚合查询仅返回统计所需列，不返回业务敏感列（如描述、附件等）</li>
 * </ul>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface BiTaskStatMapper {

    /**
     * 查询任务总数
     * ⚠️ 显式列名约束：COUNT(*)
     *
     * @return 任务总数
     */
    @Select("SELECT COUNT(*) AS count FROM oa_task WHERE del_flag = '0'")
    Long selectTaskTotalCount();

    /**
     * 查询待办任务数量
     * ⚠️ 显式列名约束：COUNT(*)
     * <p>仅统计状态为 1（待领取）和 2（进行中）的记录
     *
     * @return 待办任务数
     */
    @Select("SELECT COUNT(*) AS count FROM oa_task WHERE del_flag = '0' AND status IN (1, 2)")
    Long selectTodoTaskCount();

    /**
     * 查询进行中任务数量
     * ⚠️ 显式列名约束：COUNT(*)
     *
     * @return 进行中任务数（状态=3）
     */
    @Select("SELECT COUNT(*) AS count FROM oa_task WHERE del_flag = '0' AND status = 3")
    Long selectInProgressTaskCount();

    /**
     * 查询已完成任务数量
     * ⚠️ 显式列名约束：COUNT(*)
     *
     * @return 已完成任务数（状态=5）
     */
    @Select("SELECT COUNT(*) AS count FROM oa_task WHERE del_flag = '0' AND status = 5")
    Long selectCompletedTaskCount();

    /**
     * 查询超期任务数量
     * ⚠️ 显式列名约束：COUNT(*)
     * <p>截止时间早于当前时间且任务状态未完成（!=5）
     *
     * @return 超期任务数
     */
    @Select("""
        SELECT COUNT(*) AS count
        FROM oa_task
        WHERE del_flag = '0' AND status != 5 AND deadline < NOW()
        """)
    Long selectOverdueTaskCount();

    /**
     * 按状态查询任务数量
     * ⚠️ 显式列名约束：仅 status, count 两列
     * <p>返回列：[status, count]
     *
     * @return 状态-数量映射列表
     */
    @Select("SELECT status AS status, COUNT(*) AS count FROM oa_task WHERE del_flag = '0' GROUP BY status")
    List<Map<String, Object>> selectTaskCountByStatus();

    /**
     * 按优先级查询任务数量
     * ⚠️ 显式列名约束：仅 priority, count 两列
     * <p>返回列：[priority, count]
     *
     * @return 优先级-数量映射列表
     */
    @Select("SELECT priority AS priority, COUNT(*) AS count FROM oa_task WHERE del_flag = '0' GROUP BY priority")
    List<Map<String, Object>> selectTaskCountByPriority();

    /**
     * 按部门查询任务数量（Top10）
     * ⚠️ 显式列名约束：仅 deptId, deptName, count 三列
     * <p>返回列：[deptId, deptName, count]
     * <p>关联表：sys_dept（左联），仅取有效部门（parent_id != 0）
     *
     * @return 部门-任务数量列表（按数量降序，最多10条）
     */
    @Select("""
        SELECT
            d.dept_id AS deptId,
            d.dept_name AS deptName,
            COUNT(t.id) AS count
        FROM sys_dept d
        LEFT JOIN oa_task t ON d.dept_id = t.executor_dept_id AND t.del_flag = '0'
        WHERE d.del_flag = '0' AND d.parent_id != 0
        GROUP BY d.dept_id, d.dept_name
        ORDER BY count DESC
        LIMIT 10
        """)
    List<Map<String, Object>> selectTaskCountByDept();

    /**
     * 查询任务趋势数据（按月，近12个月）
     * ⚠️ 显式列名约束：仅 date, count 两列
     * <p>返回列：[date（YYYY-MM格式）, count]
     * <p>数据范围：创建时间在近12个月内
     *
     * @return 月度任务创建数量趋势列表
     */
    @Select("""
        SELECT
            TO_CHAR(create_time, 'YYYY-MM') AS date,
            COUNT(*) AS count
        FROM oa_task
        WHERE del_flag = '0' AND create_time >= CURRENT_DATE - INTERVAL '12 months'
        GROUP BY TO_CHAR(create_time, 'YYYY-MM')
        ORDER BY date
        """)
    List<Map<String, Object>> selectTaskTrendByMonth();

    /**
     * 查询任务趋势数据（按日，近30天）
     * ⚠️ 显式列名约束：仅 date, count 两列
     * <p>返回列：[date（YYYY-MM-DD格式）, count]
     *
     * @return 日度任务创建数量趋势列表
     */
    List<Map<String, Object>> selectTaskTrendByDay();

    /**
     * 查询任务趋势数据（按年，近5年）
     * ⚠️ 显式列名约束：仅 date, count 两列
     * <p>返回列：[date（YYYY格式）, count]
     *
     * @return 年度任务创建数量趋势列表
     */
    List<Map<String, Object>> selectTaskTrendByYear();

    /**
     * 查询任务排名（按完成数，Top20）
     * ⚠️ 显式列名约束：仅 userId, userName, completedCount, overdueCount 四列
     * <p>返回列：[userId, userName, completedCount, overdueCount]
     * <p>排序：按 completedCount 降序
     *
     * @return 任务完成数排名列表
     */
    @Select("""
        SELECT
            t.executor_id AS userId,
            t.executor_name AS userName,
            COUNT(*) AS completedCount,
            SUM(CASE WHEN t.deadline < NOW() AND t.status != 5 THEN 1 ELSE 0 END) AS overdueCount
        FROM oa_task t
        WHERE t.del_flag = '0' AND t.status = 5
        GROUP BY t.executor_id, t.executor_name
        ORDER BY completedCount DESC
        LIMIT 20
        """)
    List<Map<String, Object>> selectTaskRanking();

    /**
     * 查询个人效率数据（Top50）
     * ⚠️ 显式列名约束：仅 userId, userName, deptId, deptName, totalTaskCount,
     *                   completedTaskCount, overdueTaskCount, avgCompleteTime 八列
     * <p>返回列：[userId, userName, deptId, deptName, totalTaskCount,
     *            completedTaskCount, overdueTaskCount, avgCompleteTime]
     * <p>avgCompleteTime：已完成任务的平均完成时长（小时），仅统计有 finish_date 的记录
     *
     * @return 个人效率分析列表
     */
    @Select("""
        SELECT
            t.executor_id AS userId,
            t.executor_name AS userName,
            d.dept_id AS deptId,
            d.dept_name AS deptName,
            COUNT(*) AS totalTaskCount,
            SUM(CASE WHEN t.status = 5 THEN 1 ELSE 0 END) AS completedTaskCount,
            SUM(CASE WHEN t.deadline < NOW() AND t.status != 5 THEN 1 ELSE 0 END) AS overdueTaskCount,
            AVG(CASE WHEN t.status = 5 AND t.finish_date IS NOT NULL
                THEN EXTRACT(EPOCH FROM (t.finish_date - t.create_time)) / 3600 ELSE NULL END) AS avgCompleteTime
        FROM oa_task t
        LEFT JOIN sys_dept d ON t.executor_dept_id = d.dept_id
        WHERE t.del_flag = '0'
        GROUP BY t.executor_id, t.executor_name, d.dept_id, d.dept_name
        HAVING COUNT(*) > 0
        ORDER BY completedTaskCount DESC
        LIMIT 50
        """)
    List<Map<String, Object>> selectUserEfficiency();

    /**
     * 查询团队工作量数据
     * ⚠️ 显式列名约束：仅 deptId, deptName, memberCount（COUNT(DISTINCT）,
     *                   totalTaskCount, inProgressCount, completedCount, overdueCount 七列
     * <p>返回列：[deptId, deptName, memberCount, totalTaskCount,
     *            inProgressCount, completedCount, overdueCount]
     *
     * @return 团队工作量分析列表（按总任务数降序）
     */
    @Select("""
        SELECT
            d.dept_id AS deptId,
            d.dept_name AS deptName,
            COUNT(DISTINCT t.executor_id) AS memberCount,
            COUNT(t.id) AS totalTaskCount,
            SUM(CASE WHEN t.status = 3 THEN 1 ELSE 0 END) AS inProgressCount,
            SUM(CASE WHEN t.status = 5 THEN 1 ELSE 0 END) AS completedCount,
            SUM(CASE WHEN t.deadline < NOW() AND t.status != 5 THEN 1 ELSE 0 END) AS overdueCount
        FROM sys_dept d
        LEFT JOIN oa_task t ON d.dept_id = t.executor_dept_id AND t.del_flag = '0'
        WHERE d.del_flag = '0' AND d.parent_id != 0
        GROUP BY d.dept_id, d.dept_name
        ORDER BY totalTaskCount DESC
        """)
    List<Map<String, Object>> selectTeamWorkload();
}
