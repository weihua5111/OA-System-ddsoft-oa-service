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
 * @author ChenWeihua
 * @since JDK 25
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
     * @param notificationId 通知ID
     * @return 受影响行数
     */
    int markAsRead(String notificationId);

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
}
