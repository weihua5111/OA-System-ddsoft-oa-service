package org.flowengine.adapter.service;

import org.flowengine.adapter.dto.NotificationListDTO;
import org.flowengine.adapter.dto.NotificationQueryDTO;
import org.flowengine.adapter.dto.UnreadCountDTO;

/**
 * 用户通知应用服务接口（适配器层使用）
 *
 * 六边形架构设计：
 * - 定义在 flowengine-adapter 层
 * - 被 Controller 适配器调用
 * - 实现类在 flowengine-infrastructure 层
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
public interface INotificationAppService {

    /**
     * 获取我的通知列表
     *
     * @param userId 用户ID
     * @param query 查询条件
     * @return 通知列表
     */
    NotificationListDTO getNotificationList(String userId, NotificationQueryDTO query);

    /**
     * 获取未读通知数量
     *
     * @param userId 用户ID
     * @return 未读数量
     */
    UnreadCountDTO getUnreadCount(String userId);

    /**
     * 标记通知已读
     *
     * @param id 通知ID
     * @param userId 用户ID
     */
    void markAsRead(Long id, String userId);

    /**
     * 全部标记已读
     *
     * @param userId 用户ID
     */
    void markAllAsRead(String userId);

    /**
     * 删除通知
     *
     * @param id 通知ID
     * @param userId 用户ID
     */
    void deleteNotification(Long id, String userId);
}