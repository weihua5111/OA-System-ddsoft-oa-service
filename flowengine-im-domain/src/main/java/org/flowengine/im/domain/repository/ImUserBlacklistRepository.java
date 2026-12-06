package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.entity.ImUserBlacklist;

import java.util.List;

/**
 * IM 用户黑名单Repository。
 * 20261206-chenweihua
 */
public interface ImUserBlacklistRepository {

    /**
     * 拉黑（幂等：同一对用户重复调用不会报错，也不会产生第二条记录）。
     *
     * @param userId        拉黑发起人用户ID
     * @param blockedUserId 被拉黑用户ID
     * @param tenantId      租户编号
     */
    void add(String userId, String blockedUserId, String tenantId);

    /**
     * 解除拉黑（不存在时静默返回）。
     */
    void remove(String userId, String blockedUserId);

    /**
     * 判断 userId 是否拉黑了 blockedUserId（发送消息时的拒收判定）。
     */
    boolean exists(String userId, String blockedUserId);

    /**
     * 某用户的全部拉黑记录（按拉黑时间倒序）。
     */
    List<ImUserBlacklist> findByUserId(String userId);
}
