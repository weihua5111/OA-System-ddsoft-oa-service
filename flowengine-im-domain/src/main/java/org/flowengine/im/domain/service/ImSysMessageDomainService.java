package org.flowengine.im.domain.service;

import org.flowengine.im.domain.model.aggregate.ImSysMessage;

import java.util.List;

/**
 * IM系统消息领域服务接口
 * 定义系统通知相关的核心业务逻辑
 *
 * @author 陈伟华
 */
public interface ImSysMessageDomainService {

    ImSysMessage sendSysMessage(String userId, String toUserId,
                               String title, String content, String contentType);

    List<ImSysMessage> getUserSysMessages(String userId);

    long getUnreadCount(String userId);

    void markAsRead(String msgId);

    void markAllAsRead(String userId);
}
