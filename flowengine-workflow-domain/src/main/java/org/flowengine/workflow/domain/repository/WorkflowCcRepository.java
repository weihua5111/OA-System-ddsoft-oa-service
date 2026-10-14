package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.WorkflowCc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 流程抄送仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_cc 表的读写操作，应用层通过此接口访问抄送数据，不直接依赖 Mapper/PO。
 * <p>
 * 删除可见性（{@code del_flag = 0 OR del_flag IS NULL}）完全由 infrastructure 侧决定，
 * 端口不再重复表达。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface WorkflowCcRepository {

    /**
     * 保存抄送记录
     * <p>
     * 语义按主键分流：{@code id} 为 null 走 insert（由 MP ASSIGN_ID 回填 id 后返回），
     * {@code id} 非 null 走整条 updateById。
     * <p>
     * 整条 update 是既有行为，调用方 markAsRead 依赖"先查出来改两个字段再整体写回"，
     * 不允许在此收敛成只更新两列。
     *
     * @param cc 抄送记录
     * @return 保存后的记录（含回填/保留的主键 id）
     */
    WorkflowCc save(WorkflowCc cc);

    /**
     * 根据抄送ID查询单条
     *
     * @param ccId 抄送ID
     * @return 抄送记录，不存在时返回空
     */
    Optional<WorkflowCc> findByCcId(String ccId);

    /**
     * 根据抄送人ID查询抄送列表
     *
     * @param ccUserId 抄送人ID
     * @return 抄送列表
     */
    List<WorkflowCc> findByCcUserId(String ccUserId);

    /**
     * 根据流程实例ID查询抄送列表
     *
     * @param instId 流程实例ID
     * @return 抄送列表
     */
    List<WorkflowCc> findByInstId(String instId);

    /**
     * 根据抄送人ID和已读状态查询抄送列表
     *
     * @param ccUserId  抄送人ID
     * @param readStatus 阅读状态: 0-未读, 1-已读
     * @return 抄送列表
     */
    List<WorkflowCc> findByCcUserIdAndReadStatus(String ccUserId, Integer readStatus);

    /**
     * 标记某抄送人的全部未读抄送为已读
     *
     * @param ccUserId 抄送人ID
     * @param readTime 已读时间
     * @return 更新行数
     */
    int markAllAsRead(String ccUserId, LocalDateTime readTime);

    /**
     * 统计抄送人未读数量
     *
     * @param ccUserId 抄送人ID
     * @return 未读数量
     */
    long countUnreadByCcUserId(String ccUserId);

    /**
     * 统计抄送人总数
     *
     * @param ccUserId 抄送人ID
     * @return 抄送总数
     */
    long countByCcUserId(String ccUserId);

    /**
     * 根据抄送ID逻辑删除
     *
     * @param ccId 抄送ID
     * @return 是否真的删掉（影响行数 &gt; 0）
     */
    boolean deleteByCcId(String ccId);

    /**
     * 根据抄送ID更新阅读时间
     * <p>
     * 语义为 Mapper 既有 {@code updateReadTime}：只置该条已读，
     * 是否命中原记录由 SQL 自身的 {@code del_flag} 可见性条件决定。
     *
     * @param ccId     抄送ID
     * @param readTime 已读时间
     * @return 更新行数
     */
    int updateReadTime(String ccId, LocalDateTime readTime);

    /**
     * 根据实例ID和用户ID更新阅读时间
     * <p>
     * 语义为 Mapper 既有 {@code updateReadTimeByInstAndUser}：
     * 将该用户在实例下的未读抄送标记为已读。
     *
     * @param instId   流程实例ID
     * @param userId   用户ID
     * @param readTime 已读时间
     * @return 更新行数
     */
    int updateReadTimeByInstAndUser(String instId, String userId, LocalDateTime readTime);
}
