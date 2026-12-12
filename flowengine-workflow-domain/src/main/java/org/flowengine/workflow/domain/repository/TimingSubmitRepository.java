package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.TimingSubmit;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 定时提交仓储端口（flow_timing_submit 表，TimingSubmitMapper 列集）。
 *
 * <p>AD-002 第十批（TimingSubmitApplicationService/TimingSubmitTask 注入端口化）新增：
 * 把应用层对 infrastructure TimingSubmitMapper/TimingSubmitPO 的依赖收敛为领域语义，
 * 只放当前真正被调用的方法。Wrapper 拼装下沉适配器，端口签名纯 JDK。
 *
 * <p><b>与 {@link InstTimingSubmitRepository} 刻意分立</b>：两者落不同的表
 * （flow_timing_submit / fe_wf_timing_submit），主键与状态类型不同源，不得合并。
 * 与 {@link TimingSubmitMyListRepository}（联表只读投影）亦不同源。
 */
public interface TimingSubmitRepository {

    /**
     * 查询执行中的遗留记录（启动重置用）。
     * <p>口径逐字沿用迁移前 init 的 Wrapper：{@code status='executing' AND del_flag=0}，
     * 两条件均无条件追加，selectList 语义。
     *
     * @return 执行中记录列表；Mapper 返回 null 时返回空列表
     */
    List<TimingSubmit> findExecuting();

    /**
     * 按主键更新（MyBatis-Plus BaseMapper.updateById 语义，仅更新非 null 列）。
     * <p>全字段转 PO 后原样转交，调用方整行读改写口径不变。
     *
     * @param row 待更新记录
     * @return 受影响行数
     */
    int updateById(TimingSubmit row);

    /**
     * 统计某任务某登录名待执行的定时提交数量（自定义 SQL 原样转发）。
     *
     * @param taskId    任务ID
     * @param loginName 登录名
     * @return 待执行数量
     */
    int countPendingByTaskIdAndLoginName(String taskId, String loginName);

    /**
     * 新增一条定时提交记录（MyBatis-Plus BaseMapper.insert 语义）。
     * <p>id 由调用方显式生成（UUID）；ASSIGN_UUID 生成的主键回写入参领域对象
     * （迁移前调用方 insert 后读 getId() 组装响应/日志）。
     *
     * @param row 待插入记录
     * @return 受影响行数
     */
    int insert(TimingSubmit row);

    /**
     * 按主键查询。
     *
     * @param id 记录ID
     * @return 记录；未命中返回 null（与迁移前 PO==null 判断逐字等价）
     */
    TimingSubmit findById(String id);

    /**
     * CAS 抢占：pending 原子推进到 executing（自定义 SQL 原样转发）。
     * <p>条件含 {@code status='pending' AND del_flag=0 AND submit_time <= now}，
     * 返回 0 表示未到期/已被其他节点抢占/状态已变更，调用方必须放弃执行。
     *
     * @param id  记录ID
     * @param now 当前时间（同时写入 update_time）
     * @return 命中行数（1=抢占成功，0=放弃）
     */
    int casPendingToExecuting(String id, LocalDateTime now);

    /**
     * 按用户查询定时提交记录（自定义 SQL 原样转发，status 为 null 时查所有状态）。
     *
     * @param userId 用户ID
     * @param status 状态（可空）
     * @param limit  返回记录数
     * @param offset 偏移量
     * @return 记录列表（create_time 倒序由 Mapper SQL 承载）
     */
    List<TimingSubmit> findByUserId(String userId, String status, int limit, int offset);

    /**
     * 按任务ID+登录名查询（自定义 SQL 原样转发，del_flag=0 由 SQL 承载）。
     *
     * @param taskId    任务ID
     * @param loginName 登录名
     * @return 记录列表
     */
    List<TimingSubmit> findByTaskIdAndLoginName(String taskId, String loginName);

    /**
     * 按状态统计（统计接口用）。
     * <p>口径逐字沿用迁移前 getStatistics 的 Wrapper：{@code status=? AND del_flag=0}，
     * 两条件均无条件追加，selectCount 语义。
     *
     * @param status 状态代码
     * @return 命中数量
     */
    long countByStatus(String status);

    /**
     * 查询某用户某任务的待执行记录（批量取消用）。
     * <p>口径逐字沿用迁移前 cancelAllUserTimingSubmits 的 Wrapper：
     * {@code user_id=? AND task_id=? AND status='pending' AND del_flag=0}，
     * 四条件均无条件追加，selectList 语义。
     *
     * @param userId 用户ID
     * @param taskId 任务ID
     * @return 待执行记录列表；Mapper 返回 null 时返回空列表
     */
    List<TimingSubmit> findPendingByUserIdAndTaskId(String userId, String taskId);

    /**
     * 查询已到期的待提交记录（调度器扫描用，自定义 SQL 原样转发）。
     * <p>{@code status='pending' AND submit_time <= now AND del_flag=0}，
     * submit_time 升序 + LIMIT 由 Mapper SQL 承载。
     *
     * @param now   当前时间
     * @param limit 每轮上限
     * @return 到期记录列表（Mapper 返回 null 时原样返回 null，调用方自行判空）
     */
    List<TimingSubmit> findPendingSubmits(LocalDateTime now, int limit);

    /**
     * CAS 把 executing 原子置为 failed（调度器失败标记用，自定义 SQL 原样转发）。
     * <p>仅当记录仍是 executing 时命中 1 行；返回 0 说明状态已被改变，调用方应放弃覆盖。
     *
     * @param id         记录ID
     * @param now        更新时间
     * @param failReason 失败原因（可空）
     * @return 命中行数
     */
    int casExecutingToFailed(String id, LocalDateTime now, String failReason);
}