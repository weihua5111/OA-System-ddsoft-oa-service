package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.subscription.InstSubscribe;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程实例订阅仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_inst_subscribe 表的读写，应用层通过此接口管理"流程有变化时通知订阅者"，
 * 不直接依赖 Mapper/PO。
 * <p>
 * 与 {@code WfSubscribeNotifyRepository}（fe_wf_subscribe_notify，订阅变更的通知流水）、
 * {@code SubscriptionGateway}（按流程维度的订阅门面）都不是同一层：前两者管通知与流程级订阅，
 * 本端口只管实例级订阅记录本身。
 * <p>
 * 删除可见性（{@code del_flag = 0}）完全由 infrastructure 侧 Mapper 决定，端口不再重复表达。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface InstSubscribeRepository {

    /**
     * 检查某用户是否已订阅某实例。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstSubscribeMapper.existsByUserAndInst} 自定义 SQL，
     * 条件 {@code inst_id = ? AND user_id = ? AND del_flag = 0} 逐字保留。
     *
     * @param instId 流程实例ID
     * @param userId 用户ID
     * @return 命中条数；0 表示未订阅
     */
    int existsByUserAndInst(String instId, String userId);

    /**
     * 新增订阅并返回带回填主键的实例。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 WorkflowSubscriptionApplicationService 里的
     * {@code instSubscribeMapper.insert(subscription)}（MyBatis-Plus BaseMapper 语义，
     * id 由 ASSIGN_ID 生成并回填）。
     *
     * @param subscription 订阅领域模型（id 允许为 null，由存储端生成）
     * @return 保存后的订阅（含回填的主键 id）
     */
    InstSubscribe insert(InstSubscribe subscription);

    /**
     * 更新订阅过期时间。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstSubscribeMapper.updateExpireTime} 自定义 SQL，
     * {@code SET expire_time = ?, update_time = CURRENT_TIMESTAMP} 与 {@code del_flag = 0} 逐字保留。
     *
     * @param instId     流程实例ID
     * @param userId     用户ID
     * @param expireTime 过期时间
     * @return 受影响行数
     */
    int updateExpireTime(String instId, String userId, LocalDateTime expireTime);

    /**
     * 取消订阅（软删除）。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstSubscribeMapper.unsubscribe} 自定义 SQL。
     *
     * @param instId 流程实例ID
     * @param userId 用户ID
     * @return 受影响行数
     */
    int unsubscribe(String instId, String userId);

    /**
     * 统计某用户的订阅数量。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstSubscribeMapper.countByUser} 自定义 SQL。
     *
     * @param userId 用户ID
     * @return 订阅数量
     */
    int countByUser(String userId);

    /**
     * 分页查询某用户的订阅列表（创建时间倒序）。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstSubscribeMapper.selectByUserId} 自定义 SQL，
     * {@code LIMIT ? OFFSET ?} 与 {@code ORDER BY create_time DESC} 逐字保留。
     *
     * @param userId 用户ID
     * @param offset 偏移量
     * @param limit  返回条数上限
     * @return 订阅列表；未命中返回空列表
     */
    List<InstSubscribe> selectByUserId(String userId, int offset, int limit);

    /**
     * 查询某实例的订阅者列表（创建时间倒序）。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstSubscribeMapper.selectByInstId} 自定义 SQL。
     *
     * @param instId 流程实例ID
     * @return 订阅者列表；未命中返回空列表
     */
    List<InstSubscribe> selectByInstId(String instId);

    /**
     * 物理删除已过期且未软删除的订阅。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstSubscribeMapper.deleteExpired} 自定义 SQL。
     *
     * @param now 当前时间（SQL 侧比对 expire_time）
     * @return 受影响行数
     */
    int deleteExpired(LocalDateTime now);

    /**
     * 按主键查询订阅（不区分是否已软删除）。
     * <p>
     * 20261015-P1-7a：为收敛 {@code SubscribeController} 对 {@code InstSubscribeMapper.selectById}
     * 的直接调用而新增。语义等价 MyBatis-Plus BaseMapper.selectById —— 是否过滤 del_flag
     * 由调用方根据业务判断（取消/更新订阅前都要显式校验 del_flag）。
     *
     * @param id 订阅主键
     * @return 订阅记录；未命中返回 null
     */
    InstSubscribe findById(Long id);

    /**
     * 仅更新订阅类型与更新时间（定向列更新）。
     * <p>
     * 20261015-P1-7a：为收敛 {@code SubscribeController} 的 {@code updateById(整行快照)} 而新增。
     * 刻意不用「读整行 → 改字段 → 整行覆盖」的写法：整行覆盖会用 Controller 侧的旧快照
     * 覆盖掉并发变更（如 expire_time / del_flag），与 P1-4 认定的「丢失更新」同类。
     *
     * @param id            订阅主键
     * @param subscribeType 新的订阅类型
     * @return 受影响行数
     */
    int updateSubscribeType(Long id, String subscribeType);
}
