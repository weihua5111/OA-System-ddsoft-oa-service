package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.subscription.WfSubscribeNotify;

import java.util.List;

/**
 * 订阅通知仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_subscribe_notify 表的读写操作，应用层通过此接口访问通知数据，不直接依赖 Mapper/PO。
 * 查询条件（userId / delFlag / eventType / readStatus 过滤 + createTime 倒序）与分页全部
 * 下沉到 infrastructure 侧的适配器，端口只描述"要什么"。
 *
 */
public interface WfSubscribeNotifyRepository {

    /**
     * 写入一条通知记录
     * <p>
     * 语义等价于 MyBatis-Plus BaseMapper.insert。
     *
     * @param notify 通知记录（id 允许为 null，由存储端生成）
     * @return 受影响行数
     */
    int insert(WfSubscribeNotify notify);

    /**
     * 统计用户未读通知数量
     *
     * @param userId 用户ID
     * @return 未读数量
     */
    int countUnreadByUserId(String userId);

    /**
     * 统计用户在指定已读状态下的通知总数
     * <p>
     * 等价于迁移前 countByUserAndStatus 的 Wrapper + selectCount：userId 精确匹配、delFlag = 0，
     * readStatus 非空时追加过滤。
     *
     * @param userId     用户ID
     * @param readStatus 阅读状态（可空）
     * @return 命中数量
     */
    long countByUserIdAndStatus(String userId, String readStatus);

    /**
     * 分页查询用户通知列表（创建时间倒序）
     * <p>
     * 等价于迁移前 getNotificationList 的 Wrapper + selectPage：userId 精确匹配、delFlag = 0，
     * readStatus 非空时追加过滤。
     *
     * @param userId     用户ID
     * @param readStatus 阅读状态（可空）
     * @param pageNo     页码
     * @param pageSize   每页数量
     * @return 命中的通知列表，未命中时返回空列表
     */
    List<WfSubscribeNotify> findPageByUserId(String userId, String readStatus, int pageNo, int pageSize);

    /**
     * 分页查询用户指定事件类型的通知列表（创建时间倒序）
     * <p>
     * 等价于迁移前 getNotificationListByType 的 Wrapper + selectPage：userId 精确匹配、delFlag = 0，
     * eventType / readStatus 非空时追加过滤。
     *
     * @param userId     用户ID
     * @param eventType  事件类型（可空）
     * @param readStatus 阅读状态（可空）
     * @param pageNo     页码
     * @param pageSize   每页数量
     * @return 命中的通知列表，未命中时返回空列表
     */
    List<WfSubscribeNotify> findPageByUserIdAndEventType(String userId, String eventType, String readStatus,
                                                         int pageNo, int pageSize);

    /**
     * 标记指定通知为已读
     *
     * <p>：新增 {@code userId} 归属条件。
     * 原签名只有 notificationId，SQL 的 WHERE 仅 {@code notify_id + del_flag}，
     * 任何登录用户拿他人 notifyId 即可把别人的消息改成已读。
     * 归属不匹配时影响行数为 0，由调用方按「未命中」处理。
     *
     * @param notificationId 通知ID
     * @param userId         当前用户ID（归属条件，必传）
     * @return 受影响行数
     */
    int markAsRead(String notificationId, String userId);

    /**
     * 标记用户全部通知为已读
     *
     * @param userId 用户ID
     * @return 受影响行数
     */
    int markAllAsReadByUserId(String userId);

    /**
     * 按主键删除通知记录
     *
     * @param notificationId 通知ID
     * @return 受影响行数
     */
    int deleteById(String notificationId);

    /**
     * 按订阅ID查询通知流水（不分页）。
     * <p>
     * 7a：为收敛 {@code SubscribeController#getSubscribeMessages} 对
     * {@code WfSubscribeNotifyMapper.selectBySubscribeId} 的直接调用而新增。
     * 该接口的过滤（userId 归属）与分页原先在 Controller 里用 Stream + subList 自写，
     * 现由应用服务在领域模型上完成，端口只负责「按订阅ID取全量」。
     *
     * @param subscribeId 订阅ID
     * @return 通知列表；未命中返回空列表
     */
    List<WfSubscribeNotify> findBySubscribeId(String subscribeId);

    /**
     * 查询指定通知在指定用户名下是否存在（用于「标记已读」前的归属校验）。
     * <p>
     * 7a：为收敛 {@code SubscribeController#markAsRead} 里
     * {@code LambdaQueryWrapper.eq(notifyId).eq(userId).eq(delFlag,0).last("LIMIT 1")} 而新增。
     * 原写法把「该通知是否属于当前用户且未删除」的判断拼在 SQL 里，这里保持同一语义。
     *
     * @param notifyId 通知ID
     * @param userId   用户ID
     * @return 命中返回 true
     */
    boolean existsByNotifyIdAndUserId(String notifyId, String userId);

    // ==================== AD-002 第五批新增（ProcessInstancePurgeService 注入端口化） ====================

    /**
     * 按流程实例 ID 物理删除订阅通知行（彻底删除专用）。
     *
     * <p>口径逐字沿用 {@code WfSubscribeNotifyMapper#deleteByInstId}，本端口不做加工。
     *
     * @param instId 流程实例ID
     * @return 删除行数（Mapper 返回值原样透传）
     */
    int deleteByInstId(String instId);
}
