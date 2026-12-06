package org.flowengine.application.im.service;

/**
 * IM 用户黑名单应用服务。
 * 20261206-chenweihua
 */
public interface ImBlacklistService {

    /**
     * 拉黑指定用户（幂等）。拉黑后对方发给我的单聊消息会被拒收。
     */
    void add(String targetUserId);

    /**
     * 解除拉黑（幂等）。
     */
    void remove(String targetUserId);

    /**
     * 当前用户是否已拉黑目标用户（会话信息面板展示「拉黑 / 解除拉黑」用）。
     */
    boolean isBlocked(String targetUserId);
}
