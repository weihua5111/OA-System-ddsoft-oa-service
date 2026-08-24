package org.flowengine.bi.infrastructure.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * BI流程统计Mapper接口
 * <p>
 * ⚠️ 约束：所有方法必须显式指定列名，禁止 SELECT *
 * <p>
 * 列白名单说明：
 * <ul>
 *   <li>act_ru_execution 表仅使用的列：id_, suspension_state_, is_active_</li>
 *   <li>act_hi_procinst 表仅使用的列：id_, proc_def_id_, name_, start_user_id,
 *       start_time_, end_time_, delete_reason_</li>
 *   <li>sys_dept 表仅使用的列：dept_id, dept_name, del_flag, parent_id</li>
 *   <li>所有聚合查询仅返回统计所需列，不暴露流程变量等敏感数据</li>
 * </ul>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface BiWorkflowStatMapper {

    /**
     * 查询流程实例总数
     * ⚠️ 显式列名约束：COUNT(*)
     * <p>统计 suspension_state_ = 1（未挂起）的执行记录
     *
     * @return 流程实例总数
     */
    @Select("SELECT COUNT(*) AS count FROM act_ru_execution WHERE suspension_state_ = 1")
    Long selectWorkflowTotalCount();

    /**
     * 查询运行中流程数量
     * ⚠️ 显式列名约束：COUNT(*)
     * <p>同时满足 is_active_ = true 且 suspension_state_ = 1
     *
     * @return 运行中流程数
     */
    @Select("""
        SELECT COUNT(*) AS count
        FROM act_ru_execution
        WHERE is_active_ = true AND suspension_state_ = 1
        """)
    Long selectRunningWorkflowCount();

    /**
     * 查询已完成流程数量
     * ⚠️ 显式列名约束：COUNT(*)
     * <p>历史表中 end_time IS NOT NULL 表示已正常结束
     *
     * @return 已完成流程数
     */
    @Select("SELECT COUNT(*) AS count FROM act_hi_procinst WHERE end_time IS NOT NULL")
    Long selectCompletedWorkflowCount();

    /**
     * 查询已取消流程数量
     * ⚠️ 显式列名约束：COUNT(*)
     * <p>delete_reason_ = 'CANCELLED' 表示被手动取消
     *
     * @return 已取消流程数
     */
    @Select("SELECT COUNT(*) AS count FROM act_hi_procinst WHERE delete_reason_ = 'CANCELLED'")
    Long selectCancelledWorkflowCount();

    /**
     * 按流程类型查询数量（Top10）
     * ⚠️ 显式列名约束：仅 processName, count 两列
     * <p>返回列：[processName, count]
     *
     * @return 流程类型-数量映射列表（按数量降序）
     */
    @Select("""
        SELECT
            p.name_ AS processName,
            COUNT(*) AS count
        FROM act_hi_procinst p
        GROUP BY p.name_
        ORDER BY count DESC
        LIMIT 10
        """)
    List<Map<String, Object>> selectWorkflowCountByType();

    /**
     * 按部门查询流程数量（Top10）
     * ⚠️ 显式列名约束：仅 deptId, deptName, count 三列
     * <p>返回列：[deptId, deptName, count]
     * <p>关联方式：dept_id 与 start_user_id 字符串匹配（依赖业务层规范）
     *
     * @return 部门-流程数量映射列表（按数量降序）
     */
    @Select("""
        SELECT
            d.dept_id AS deptId,
            d.dept_name AS deptName,
            COUNT(p.id_) AS count
        FROM sys_dept d
        LEFT JOIN act_hi_procinst p ON CAST(d.dept_id AS VARCHAR) = p.start_user_id_
        WHERE d.del_flag = '0' AND d.parent_id != 0
        GROUP BY d.dept_id, d.dept_name
        ORDER BY count DESC
        LIMIT 10
        """)
    List<Map<String, Object>> selectWorkflowCountByDept();

    /**
     * 查询流程趋势数据（按月，近12个月）
     * ⚠️ 显式列名约束：仅 date, count 两列
     * <p>返回列：[date（YYYY-MM格式）, count]
     *
     * @return 月度流程发起数量趋势列表
     */
    @Select("""
        SELECT
            TO_CHAR(p.start_time_, 'YYYY-MM') AS date,
            COUNT(*) AS count
        FROM act_hi_procinst p
        WHERE p.start_time_ >= CURRENT_DATE - INTERVAL '12 months'
        GROUP BY TO_CHAR(p.start_time_, 'YYYY-MM')
        ORDER BY date
        """)
    List<Map<String, Object>> selectWorkflowTrendByMonth();

    /**
     * 查询流程趋势数据（按日，近30天）
     * ⚠️ 显式列名约束：仅 date, count 两列
     * <p>返回列：[date（YYYY-MM-DD格式）, count]
     *
     * @return 日度流程发起数量趋势列表
     */
    List<Map<String, Object>> selectWorkflowTrendByDay();

    /**
     * 查询流程趋势数据（按年，近5年）
     * ⚠️ 显式列名约束：仅 date, count 两列
     * <p>返回列：[date（YYYY格式）, count]
     *
     * @return 年度流程发起数量趋势列表
     */
    List<Map<String, Object>> selectWorkflowTrendByYear();

    /**
     * 查询流程效率数据
     * ⚠️ 显式列名约束：仅 avgProcessTime, minProcessTime, maxProcessTime 三列
     * <p>返回列：[avgProcessTime, minProcessTime, maxProcessTime]
     * <p>时长单位：小时，仅统计有结束时间的流程
     *
     * @return 流程处理时长统计（平均/最小/最大）
     */
    @Select("""
        SELECT
            AVG(EXTRACT(EPOCH FROM (p.end_time - p.start_time_)) / 3600) AS avgProcessTime,
            MIN(EXTRACT(EPOCH FROM (p.end_time - p.start_time_)) / 3600) AS minProcessTime,
            MAX(EXTRACT(EPOCH FROM (p.end_time - p.start_time_)) / 3600) AS maxProcessTime
        FROM act_hi_procinst p
        WHERE p.end_time IS NOT NULL
        """)
    Map<String, Object> selectWorkflowEfficiency();

    /**
     * 查询流程排名（Top20）
     * ⚠️ 显式列名约束：仅 processDefinitionId, processName, startCount, avgProcessTime 四列
     * <p>返回列：[processDefinitionId, processName, startCount, avgProcessTime]
     * <p>avgProcessTime：已完成流程的平均处理时长（小时）
     *
     * @return 流程发起数量排名列表（按 startCount 降序）
     */
    @Select("""
        SELECT
            p.proc_def_id_ AS processDefinitionId,
            p.name_ AS processName,
            COUNT(*) AS startCount,
            AVG(EXTRACT(EPOCH FROM (p.end_time - p.start_time_)) / 3600) AS avgProcessTime
        FROM act_hi_procinst p
        WHERE p.end_time IS NOT NULL
        GROUP BY p.proc_def_id_, p.name_
        ORDER BY startCount DESC
        LIMIT 20
        """)
    List<Map<String, Object>> selectWorkflowRanking();
}
