package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 定时提交 Mapper
 */
@Mapper
public interface TimingSubmitMapper extends BaseMapper<TimingSubmitPO> {

    /** 与 TimingSubmitPO 字段一一对应的列集，替代 SELECT * */
    String COLUMNS = "id, inst_id, task_id, step_id, proc_id, user_id, login_name, opinion, result, "
            + "submit_time, status, execute_time, fail_reason, retry_count, create_time, update_time, "
            + "tenant_id, del_flag";

    /**
     * 查询待提交的定时任务
     * 用于调度器执行定时提交
     * <p>
     * 20261219-chenweihua：显式列名替代 SELECT *——调度器每次扫描都要把整行读回来，
     * 而这张表会随历史定时任务持续增长（该语句在慢日志里单条 10s）。
     * 列集与 TimingSubmitPO 的 18 个字段一一对应，行为不变。
     *
     * @param now 当前时间
     * @return 待提交的定时任务列表
     */
    @Select("SELECT " + COLUMNS + " FROM flow_timing_submit " +
            "WHERE status = 'pending' " +
            "AND submit_time <= #{now} " +
            "AND del_flag = 0 " +
            "ORDER BY submit_time ASC " +
            "LIMIT #{limit}")
    List<TimingSubmitPO> selectPendingSubmits(@Param("now") LocalDateTime now,
                                              @Param("limit") int limit);

    /**
     * CAS 抢占，把 pending 原子地推进到 executing。
     * <p>为什么必须条件更新而不是「先 select 判断状态、再 updateById」：
     * 调度器每分钟扫描一次且为多实例部署，两台节点可能同时读到同一条 pending 记录，
     * 先判断后更新在并发下两边都会通过状态检查并各自执行一遍，
     * 导致同一任务被自动审批两次、流程被推进两步、审批意见重复写入。
     * <p>为什么条件里还要带 submit_time &lt;= #{now}：
     * 「只有到期才执行」此前只是调用方的约定 —— 扫描路径查了到期时间、JVM 调度路径按 submitTime 算延迟，
     * 但 CAS 本身并不校验。一旦将来新增一个「立即执行」或补偿重试的入口直接调
     * executeTimingSubmit，未到期的记录也会被抢占并提交。
     * 把到期条件放进 CAS，是把约定变成数据库层的强制不变量，而不是依赖每个调用方都记得过滤。
     * <p>返回 0 表示未到期、已被其他节点抢占或状态已变更，调用方应直接放弃，不可继续执行。
     */
    @Update("UPDATE flow_timing_submit SET status = 'executing', update_time = #{now} " +
            "WHERE id = #{id} AND status = 'pending' AND del_flag = 0 AND submit_time <= #{now}")
    int casPendingToExecuting(@Param("id") String id, @Param("now") LocalDateTime now);

    /**
     * 14）：CAS 把 executing 原子地置为 failed。
     * <p>原实现先 selectById、再 setStatus("failed")、updateById 整行覆盖：
     * 异常抛出与标记之间，记录可能已被重试改回 pending，或被其他节点推进为 completed，
     * 整行覆盖会把这些新状态抹掉。条件更新只在仍是 executing 时命中 1 行；
     * 返回 0 说明状态已被改变，调用方应放弃、不覆盖当前状态。
     *
     * @param id         记录ID
     * @param now        更新时间
     * @param failReason 失败原因（可空）
     * @return 命中行数（1=标记成功，0=状态已变更未覆盖）
     */
    @Update("UPDATE flow_timing_submit SET status = 'failed', update_time = #{now}, fail_reason = #{failReason} " +
            "WHERE id = #{id} AND status = 'executing' AND del_flag = 0")
    int casExecutingToFailed(@Param("id") String id,
                             @Param("now") LocalDateTime now,
                             @Param("failReason") String failReason);

    /**
     * 根据任务ID和登录名查询
     *
     * @param taskId 任务ID
     * @param loginName 登录名
     * @return 定时提交记录
     */
    @Select("SELECT " + COLUMNS + " FROM flow_timing_submit " +
            "WHERE task_id = #{taskId} " +
            "AND login_name = #{loginName} " +
            "AND del_flag = 0")
    List<TimingSubmitPO> selectByTaskIdAndLoginName(@Param("taskId") String taskId,
                                                    @Param("loginName") String loginName);

    /**
     * 统计待提交的定时任务数量
     *
     * @param taskId 任务ID
     * @param loginName 登录名
     * @return 待提交数量
     */
    @Select("SELECT COUNT(*) FROM flow_timing_submit " +
            "WHERE task_id = #{taskId} " +
            "AND login_name = #{loginName} " +
            "AND status = 'pending' " +
            "AND del_flag = 0")
    int countPendingByTaskIdAndLoginName(@Param("taskId") String taskId,
                                         @Param("loginName") String loginName);

    /**
     * 根据用户ID查询定时提交记录
     *
     * @param userId 用户ID
     * @param status 状态（传入null查询所有状态）
     * @param limit 返回记录数
     * @param offset 偏移量
     * @return 定时提交记录列表
     */
    @Select("<script>" +
            "SELECT " + COLUMNS + " FROM flow_timing_submit " +
            "WHERE user_id = #{userId} " +
            "<if test='status != null'> AND status = #{status} </if>" +
            "AND del_flag = 0 " +
            "ORDER BY create_time DESC " +
            "LIMIT #{limit} OFFSET #{offset}" +
            "</script>")
    List<TimingSubmitPO> selectByUserId(@Param("userId") String userId,
                                       @Param("status") String status,
                                       @Param("limit") int limit,
                                       @Param("offset") int offset);
}
