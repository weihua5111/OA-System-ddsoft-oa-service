package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.ChatSessionDTO;
import org.flowengine.application.im.dto.MessageDTO;

import java.util.List;
import java.util.Map;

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

    /**
     * 批量获取IM用户详情（合并转发等场景预热发送者名称）。
     * <p>
     * 与逐条调用 {@link #getIMUserInfo(String)} 结果一致：查不到或非系统数字用户ID时值为 null，
     * 区别只是把 N 次单条 SQL 合并为一次 {@code user_id IN (...)}。
     * </p>
     * <p>
     * 返回的 Map 一定包含入参中每个 id（去重后），缺失的键等价于「查不到」，
     * 调用方无需再判断 key 是否存在。
     * </p>
     *
     * @param userIds 用户ID列表
     * @return userId → 用户详情（可能为 null）
     */
    Map<String, Object> getIMUserInfoBatch(List<String> userIds);
}
