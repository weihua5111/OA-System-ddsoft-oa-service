package org.flowengine.meeting.infrastructure.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.flowengine.meeting.infrastructure.persistence.StatisticsPO;

/**
 * 统计看板一次性聚合 Mapper（@Select 注解零 XML）。
 *
 * <p><b>SQL 形态</b>：12 个「无别名标量子查询」并入一条 SELECT。每个子查询只有一张表、
 * 没有表别名，TenantLineInnerInterceptor 逐条注入 tenant_id 时条件无歧义；SQL 内不手写
 * tenant_id，避免与插件注入重复。刻意不用 JOIN 派生表 / CTE / 嵌套子查询——那些形态会引入
 * 别名或把子查询埋进函数参数，租户改写容易失配。closeRate 也用单个顶层标量子查询
 * （CASE/SUM + NULLIF），不把子查询嵌进 COALESCE/CAST 内部。</p>
 *
 * <p><b>注解 SQL 按 XML 片段解析</b>：不等值用 !=（禁裸 &lt;）；列别名一律小写下划线
 * （PG 折叠未加引号别名为小写），配合全局 mapUnderscoreToCamelCase=true 落到 PO 驼峰字段。</p>
 *
 * <p><b>状态字面量对应常量</b>（SQL 不能直接引用 Java 常量，故写字面量并在此说明）：
 * 'published' = MeetingStateMachine.PUBLISHED；'ongoing' = MeetingStateMachine.ONGOING；
 * 'completed'/'archived' = MeetingStateMachine.COMPLETED / ARCHIVED；
 * 'enabled' = MeetingRoom.ENABLED；'cancelled' = ReservationStateMachine.CANCELLED；
 * 'todo'/'doing'/'done' = TaskStateMachine.TODO / DOING / DONE。
 * 日期「今天」= PostgreSQL CURRENT_DATE，等价于 Java LocalDate.now()（Docker TZ=Asia/Shanghai）。
 * 全部子查询均带 del_flag='0'，与领域既有口径一致。</p>
 */
@Mapper
public interface MeetingStatisticsMapper {

    /** 一次往返取回全部 12 项指标。无 FROM 的 SELECT 恒返回一行，调用方无需判空。 */
    @Select("""
            SELECT
              (SELECT COUNT(*) FROM mt_meeting WHERE del_flag = '0') AS total,
              (SELECT COUNT(*) FROM mt_meeting WHERE del_flag = '0' AND status = 'published') AS published,
              (SELECT COUNT(*) FROM mt_meeting WHERE del_flag = '0' AND status = 'ongoing') AS ongoing,
              (SELECT COUNT(*) FROM mt_meeting WHERE del_flag = '0'
                 AND status IN ('completed', 'archived')) AS completed,
              (SELECT COUNT(*) FROM mt_meeting WHERE del_flag = '0' AND use_date = CURRENT_DATE) AS today,
              (SELECT COUNT(*) FROM mt_room WHERE del_flag = '0') AS rooms,
              (SELECT COUNT(*) FROM mt_room WHERE del_flag = '0' AND status = 'enabled') AS rooms_enabled,
              (SELECT COUNT(*) FROM mt_reservation WHERE del_flag = '0'
                 AND use_date = CURRENT_DATE AND status != 'cancelled') AS today_reservations,
              (SELECT COUNT(*) FROM mt_task WHERE del_flag = '0'
                 AND status IN ('todo', 'doing')) AS pending_tasks,
              (SELECT COUNT(*) FROM mt_task WHERE del_flag = '0'
                 AND status != 'done' AND CURRENT_DATE > due_date) AS overdue_tasks,
              (SELECT COUNT(*) FROM mt_signin WHERE del_flag = '0') AS signins,
              (SELECT COALESCE(
                         SUM(CASE WHEN status = 'done' THEN 1.0 ELSE 0.0 END) * 100.0 / NULLIF(COUNT(*), 0),
                         0.0)
                 FROM mt_task WHERE del_flag = '0') AS close_rate
            """)
    StatisticsPO aggregate();
}
