package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO;

import java.util.List;

/**
 * 流程操作日志Mapper接口
 */
@Mapper
public interface ProcessOperateLogMapper extends BaseMapper<ProcessOperateLogPO> {

    /**
     * 根据流程实例ID查询日志
     */
    @Select("SELECT id, process_instance_id, step_instance_id, task_id, operator, action, comment, before_status, after_status, ip_address, user_agent, extra_data, create_by, create_time, operate_time FROM fe_wf_operate_log WHERE process_instance_id = #{processInstanceId} ORDER BY create_time DESC")
    java.util.List<ProcessOperateLogPO> selectByProcessInstanceId(@Param("processInstanceId") String processInstanceId);

    /**
     * 根据任务ID查询日志
     */
    @Select("SELECT id, process_instance_id, step_instance_id, task_id, operator, action, comment, before_status, after_status, ip_address, user_agent, extra_data, create_by, create_time, operate_time FROM fe_wf_operate_log WHERE task_id = #{taskId} ORDER BY create_time DESC")
    java.util.List<ProcessOperateLogPO> selectByTaskId(@Param("taskId") String taskId);

    /**
     * 根据操作人查询日志
     */
    @Select("SELECT id, process_instance_id, step_instance_id, task_id, operator, action, comment, before_status, after_status, ip_address, user_agent, extra_data, create_by, create_time, operate_time FROM fe_wf_operate_log WHERE operator = #{operator} ORDER BY create_time DESC")
    java.util.List<ProcessOperateLogPO> selectByOperator(@Param("operator") String operator);

    /**
     * 20260721-新增：自定义INSERT，解决 BaseMapper.insert 不生成 operator/action 列的问题。
     *
     * <p>根因：
     * - fe_wf_operate_log 表有 15 列，PO 有多个字段被 @TableField(exist=false) 排除
     * - BaseMapper.insert 根据「被 @TableField(exist=false) 排除后剩余的字段」生成 SQL，
     *   只包含 4 列（id, process_instance_id, step_instance_id, operate_time）
     * - 但 DB 表的 operator 和 action 是 NOT NULL 列，导致插入失败：
     *   "null value in column operator violates not-null constraint"
     *
     * <p>注意事项：
     * - 因为方法参数是 @Param("po")，SQL 中所有属性引用必须加 po. 前缀（MyBatis 规范）
     * - operate_time 和 create_time 在 DB 层有 DEFAULT CURRENT_TIMESTAMP，SQL 中不出现
     * - del_flag / operator_name / operate_type / operate_content / approval_result 表中无此列
     *
     * @param po 流程操作日志 PO（由 ProcessOperateLogService 保证 po.operator / po.action 非空）
     * @return 影响行数
     */
    @Insert("<script>"
            + "INSERT INTO fe_wf_operate_log ("
            + "  id, process_instance_id, step_instance_id, task_id, "
            + "  operator, action, comment, before_status, after_status, "
            + "  ip_address, user_agent, extra_data, create_by"
            + ") VALUES ("
            + "  #{po.id}, #{po.processInstanceId}, #{po.stepInstanceId}, #{po.taskId}, "
            + "  #{po.operator}, #{po.action}, #{po.comment}, #{po.beforeStatus}, #{po.afterStatus}, "
            + "  #{po.ipAddress}, #{po.userAgent}, #{po.extraData}, #{po.createBy}"
            + ")"
            + "</script>")
    int insertWithAllColumns(@Param("po") ProcessOperateLogPO po);

    /**
     * 20260721-新增：安全插入操作日志（null 容忍版本）。
     *
     * <p>功能与 insertWithAllColumns 相同，但做运行时兜底：
     * - operator 为空时自动填充 "unknown"（避免 NOT NULL 约束报错）
     * - action 为空时自动填充 "UNKNOWN"（避免 NOT NULL 约束报错）
     *
     * <p>注意：PG 不支持 NULLIF(column, #{param}) 的 bind param 形式（会将 param 当字符串字面量比较），
     * 所以空字符串兜底在 Java 层（ProcessOperateLogService）做，SQL 只做直接参数替换。
     *
     * @param po 流程操作日志 PO
     * @return 影响行数
     */
    @Insert("<script>"
            + "INSERT INTO fe_wf_operate_log ("
            + "  id, process_instance_id, step_instance_id, task_id, "
            + "  operator, action, comment, before_status, after_status, "
            + "  ip_address, user_agent, extra_data, create_by"
            + ") VALUES ("
            + "  #{po.id}, #{po.processInstanceId}, #{po.stepInstanceId}, #{po.taskId}, "
            + "  COALESCE(NULLIF(#{po.operator}, ''), 'unknown'), "
            + "  COALESCE(NULLIF(#{po.action},    ''), 'UNKNOWN'), "
            + "  #{po.comment}, #{po.beforeStatus}, #{po.afterStatus}, "
            + "  #{po.ipAddress}, #{po.userAgent}, #{po.extraData}, #{po.createBy}"
            + ")"
            + "</script>")
    int insertSafe(@Param("po") ProcessOperateLogPO po);

    /**
     * 物理删除：根据 proc_key 删除该流程所有操作日志（用于彻底删除级联清理）
     * 通过 inst_id = process_instance_id 关联 fe_wf_inst_info WHERE proc_key
     */
    @Delete("DELETE FROM fe_wf_operate_log WHERE process_instance_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);

    /**
     * 20261018-chenweihua-新增：按「流程定义 + 操作时间区间」统计<b>各步骤</b>的办理次数。
     *
     * <p>背景：{@code ProcessMonitorController#countInstStepDealNum} 要的是
     * 「某流程在指定日期区间内每个节点各办了多少件」。原实现没有任何查询能力，
     * 只有 {@code countByInstIdAndStepIdAndOperator}（按实例+步骤+人）与
     * {@code countByProcessInstanceId}（按实例），都表达不了这个口径。
     *
     * <p>为什么不按实例逐个再按步骤查：那正是 N+1 —— 区间内 500 个实例就是 500 次查询。
     * 这里用一条 JOIN + GROUP BY 让数据库一次算完。
     *
     * <p>口径说明：
     * <ul>
     *   <li>关联键是 {@code fe_wf_operate_log.process_instance_id = fe_wf_inst_info.inst_id}，
     *       与本类 {@link #deleteByProcKey} 的关联方式保持一致。</li>
     *   <li>时间过滤用 {@code operate_time}（办理发生时间），不是 {@code create_time}（日志落库时间）——
     *       「办理了多少件」按发生时间统计才有意义。</li>
     *   <li>不按 operator 过滤：监控看板的语义是「这个流程整体办了多少件」，
     *       按人过滤是「我的待办」，那是另一套接口的职责。</li>
     * </ul>
     *
     * @param procKey  流程定义 key（{@code fe_wf_inst_info.proc_key}）
     * @param timeFrom 区间起（含），格式 {@code yyyy-MM-dd HH:mm:ss}；为空则不限下界
     * @param timeTo   区间止（含），格式 {@code yyyy-MM-dd HH:mm:ss}；为空则不限上界
     * @return 每行 {@code {stepId, stepInstanceId, count}}，按 count 降序；无命中返回空列表
     */
    @Select("<script>"
            + "SELECT l.step_instance_id AS \"stepId\", l.step_instance_id AS \"stepInstanceId\", COUNT(*) AS \"count\" "
            + "FROM fe_wf_operate_log l "
            + "JOIN fe_wf_inst_info i ON i.inst_id = l.process_instance_id "
            + "WHERE i.proc_key = #{procKey} "
            + "<if test='timeFrom != null and timeFrom != \"\"'>AND l.operate_time &gt;= #{timeFrom} </if>"
            + "<if test='timeTo != null and timeTo != \"\"'>AND l.operate_time &lt;= #{timeTo} </if>"
            + "GROUP BY l.step_instance_id "
            + "ORDER BY COUNT(*) DESC"
            + "</script>")
    java.util.List<java.util.Map<String, Object>> countGroupByStepIdForProcKey(
            @Param("procKey") String procKey,
            @Param("timeFrom") String timeFrom,
            @Param("timeTo") String timeTo);
}
