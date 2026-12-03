package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.model.filemanager.repository.UserFollowRepository;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 */
@Slf4j
@Service
public class FeUserFollowService {

    private final UserFollowRepository followRepository;

    public FeUserFollowService(UserFollowRepository followRepository) {
        this.followRepository = followRepository;
    }

    // ==================== 关注类型常量 ====================

    /** 关注类型: 关注用户 */
    public static final String FOLLOW_TYPE_USER = "1";

    /** 关注类型: 关注文件 */
    public static final String FOLLOW_TYPE_FILE = "2";

    /** 关注类型: 关注文库 */
    public static final String FOLLOW_TYPE_LIBRARY = "3";

    // ==================== 关注操作 ====================

    /**
     * @param userId 关注者用户ID
     * @param followType 关注类型
     * @param followId 被关注目标ID
     * @param userName 操作人名称
     * @return true-成功, false-已关注或其他失败
     */
    public boolean follow(String userId, String followType, String followId, String userName) {
        // 检查是否已关注
        if (followRepository.exists(userId, followType, followId)) {
            log.warn("用户 {} 已关注该目标", userId);
            return false;
        }

        return followRepository.add(userId, followType, followId, userName);
    }

    /**
     * @param userId 关注者用户ID
     * @param followType 关注类型
     * @param followId 被关注目标ID
     * @return true-成功, false-未关注或其他失败
     */
    public boolean unfollow(String userId, String followType, String followId) {
        return followRepository.remove(userId, followType, followId);
    }

    /**
     * @param userId 关注者用户ID
     * @param followType 关注类型
     * @param followId 被关注目标ID
     * @return true-已关注, false-未关注
     */
    public boolean isFollowing(String userId, String followType, String followId) {
        return followRepository.isFollowing(userId, followType, followId);
    }

    // ==================== 关注列表查询 ====================

    /**
     * @param userId 关注者用户ID
     * @param followType 关注类型（可选）
     * @param pageNo 页码
     * @param pageSize 每页数量
     * @return 关注列表
     */
    public Map<String, Object> getFollowingList(String userId, String followType, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        return Map.of(
                "list", followRepository.followingList(userId, followType, offset, pageSize),
                "total", followRepository.followingListCount(userId, followType),
                "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * @param followId 被关注目标ID
     * @param followType 关注类型
     * @param pageNo 页码
     * @param pageSize 每页数量
     * @return 粉丝列表
     */
    public Map<String, Object> getFollowersList(String followId, String followType, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        return Map.of(
                "list", followRepository.followersList(followId, followType, offset, pageSize),
                "total", followRepository.followersListCount(followId, followType),
                "pageNo", pageNo, "pageSize", pageSize);
    }

    // ==================== 统计数量 ====================

    /**
     * @param userId 关注者用户ID
     * @return 关注数量
     */
    public int getFollowingCount(String userId) {
        return followRepository.countFollowing(userId);
    }

    /**
     * @param followId 被关注目标ID
     * @param followType 关注类型
     * @return 粉丝数量
     */
    public int getFollowersCount(String followId, String followType) {
        return followRepository.countFollowers(followId, followType);
    }

    /**
     * @param userId 关注者用户ID
     * @param followId 被关注目标ID（可选，用于获取粉丝数）
     * @param followType 关注类型
     * @return 统计信息
     */
    public Map<String, Object> getFollowStats(String userId, String followId, String followType) {
        Map<String, Object> stats = new HashMap<>();
        stats.put("followingCount", getFollowingCount(userId));
        if (followId != null && followType != null) {
            stats.put("followersCount", getFollowersCount(followId, followType));
            stats.put("isFollowing", isFollowing(userId, followType, followId));
        }
        return stats;
    }
}
