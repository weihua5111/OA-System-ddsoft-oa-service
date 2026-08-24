package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.ChatSessionDTO;
import org.flowengine.application.im.dto.MessageDTO;

import java.util.List;

/**
 * 会话管理应用服务接口（DDD Application 层）
 * 封装会话相关业务逻辑：会话列表、群列表、置顶、免打扰等
 *
 * @author 陈伟华
 */
public interface ImSessionApplicationService {

    List<ChatSessionDTO> findListLayimUser();

    List<org.flowengine.application.im.dto.GroupDTO> getMyGroups();

    void removeSession(String toUserId, String type);

    default void removeSession(String toUserId) {
        removeSession(toUserId, "friend");
    }

    void topSession(String toUserId, String type);

    void untopSession(String toUserId, String type);

    void setNotDisturb(String toUserId, String type, boolean notDisturb);

    List<ChatSessionDTO> getAllUnreadSessions(String userId);

    void clearUnread(String toUserId, String type);

    void markUnread(String toUserId, String type, int unreadCount);

    /**
     * 创建或获取会话
     * @param toUserId 目标用户ID
     * @param type 会话类型（friend/group）
     * @return 会话信息
     */
    ChatSessionDTO findOrCreateSession(String toUserId, String type);

    /**
     * 获取IM用户详情（不受数据权限限制）
     * @param userId 用户ID
     * @return 用户详情
     */
    Object getIMUserInfo(String userId);
}
