package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkNameConfigPO;

/**
 * 工作名称配置 Mapper 接口。
 * <p>
 * 持久化对象 {@link WorkNameConfigPO} 对应数据库表 {@code fe_wf_work_name_config}，
 * 字段映射由 {@link org.apache.ibatis.annotations.TableField} 注解控制。
 * </p>
 * <p>
 * 与 J2EE 老版 mapper 的不同点：
 * <ul>
 *   <li>{@code selectByProcId} 在 XML 中实现，PostgreSQL 仅取唯一一条；</li>
 *   <li>{@code upsertWorkNameConfig} 使用 PostgreSQL 原生 upsert（{@code INSERT ... ON CONFLICT}），
 *       序列名称以建表 DDL 中实际命名为准（{@code fe_wf_work_name_config_id_seq}），避免序列不匹配；</li>
 *   <li>所有 SQL 入口必须按 proc_id 唯一匹配，避免一次操作误更新多行。</li>
 * </ul>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface WorkNameConfigMapper extends BaseMapper<WorkNameConfigPO> {

    /**
     * 根据流程定义ID查询配置（仅返回一条，无记录返回 null）。
     *
     * @param procId 流程定义ID（与前端 WorkNameExpressionDTO.definitionId 对应）
     * @return 配置 PO；无记录返回 null
     */
    WorkNameConfigPO selectByProcId(@Param("procId") String procId);

    /**
     * 保存或更新工作名称表达式配置（PostgreSQL upsert）。
     * <p>
     * 约束：
     * <ul>
     *   <li>{@code proc_id} 上有唯一索引（{@code idx_work_name_proc_id}）；冲突时按 ON CONFLICT 更新；</li>
     *   <li>{@code max_number} 用于自动编号递增（{N} 占位符解析时使用），保存时通常为 0 或当前最大值。</li>
     * </ul>
     *
     * @param procId               流程定义ID（必填）
     * @param autoBeginNumber      自动编号计数器起始值（默认 1）
     * @param autoNumberLength     自动编号显示长度（默认 0 表示按实际位数显示）
     * @param workNameExpression   工作名称表达式（可为 null 表示使用默认）
     * @param maxNumber            当前最大编号（默认 0）
     * @return 影响行数（1=新增/更新，0=未变化）
     */
    @Update("""
        INSERT INTO fe_wf_work_name_config
            (id, proc_id, auto_begin_number, auto_number_length, work_name_expression,
             max_number, create_time, update_time)
        VALUES
            (nextval('fe_wf_work_name_config_id_seq'), #{procId}, #{autoBeginNumber}, #{autoNumberLength},
             #{workNameExpression}, COALESCE(#{maxNumber}, 0), CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
        ON CONFLICT (proc_id) DO UPDATE SET
            auto_begin_number = EXCLUDED.auto_begin_number,
            auto_number_length = EXCLUDED.auto_number_length,
            work_name_expression = EXCLUDED.work_name_expression,
            max_number = EXCLUDED.max_number,
            update_time = CURRENT_TIMESTAMP
        """)
    int upsertWorkNameConfig(@Param("procId") String procId,
                             @Param("autoBeginNumber") Integer autoBeginNumber,
                             @Param("autoNumberLength") Integer autoNumberLength,
                             @Param("workNameExpression") String workNameExpression,
                             @Param("maxNumber") Integer maxNumber);

    /**
     * 20261121-chenweihua：{N} 自动编号原子取号（工作名称表达式运行时求值用）。
     * <p>
     * 单条 {@code UPDATE ... RETURNING} 完成「取旧值 + 递增 + 写回」，并发发起时由
     * PostgreSQL 行锁串行化，保证不重号；{@code GREATEST} 保证首个编号不低于
     * {@code auto_begin_number}（配置把起始值调大后立即生效，无需手工改 max_number）。
     * <p>
     * 注意必须用 {@code @Select}：PgJDBC 下带 RETURNING 的语句只有走 executeQuery
     * 才能拿到结果集（{@code @Update}/{@code @Insert} 只返回 update count，参见
     * WorkflowModelMapper#insertReturningId 的教训注释）。
     *
     * @param procId 流程定义ID（模型主键，与配置表 proc_id 对应）
     * @return 本次分配到的新编号；无配置行时返回 null
     */
    @Select("""
        UPDATE fe_wf_work_name_config
        SET max_number = GREATEST(COALESCE(max_number, 0), COALESCE(auto_begin_number, 1) - 1) + 1,
            update_time = CURRENT_TIMESTAMP
        WHERE proc_id = #{procId}
        RETURNING max_number
        """)
    Integer nextNumber(@Param("procId") String procId);
}