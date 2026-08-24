package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeUserFollowMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeUserFollowPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260603-用户关注服务
 */
@Slf4j
@Service
public class FeUserFollowService {

    private final FeUserFollowMapper followMapper;

    public FeUserFollowService(FeUserFollowMapper followMapper) {
        this.followMapper = followMapper;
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
     * 20260603-关注
     * @param userId 关注者用户ID
     * @param followType 关注类型
     * @param followId 被关注目标ID
     * @param userName 操作人名称
     * @return true-成功, false-已关注或其他失败
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean follow(String userId, String followType, String followId, String userName) {
        // 检查是否已关注
        FeUserFollowPO exist = followMapper.selectByUserAndTarget(userId, followType, followId);
        if (exist != null) {
            log.warn("用户 {} 已关注该目标", userId);
            return false;
        }

        // 创建关注记录
        FeUserFollowPO po = new FeUserFollowPO();
        po.setUserId(userId);
        po.setFollowType(followType);
        po.setFollowId(followId);
        po.setFollowCount(0);
        po.setCreateBy(userName);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy(userName);
        po.setUpdateTime(LocalDateTime.now());
        po.setDelFlag("0");

        int result = followMapper.insert(po);
        return result > 0;
    }

    /**
     * 20260603-取消关注
     * @param userId 关注者用户ID
     * @param followType 关注类型
     * @param followId 被关注目标ID
     * @return true-成功, false-未关注或其他失败
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean unfollow(String userId, String followType, String followId) {
        int result = followMapper.deleteByUserAndTarget(userId, followType, followId);
        return result > 0;
    }

    /**
     * 20260603-检查是否已关注
     * @param userId 关注者用户ID
     * @param followType 关注类型
     * @param followId 被关注目标ID
     * @return true-已关注, false-未关注
     */
    public boolean isFollowing(String userId, String followType, String followId) {
        Integer count = followMapper.checkIsFollowing(userId, followType, followId);
        return count != null && count > 0;
    }

    // ==================== 关注列表查询 ====================

    /**
     * 20260603-获取用户的关注列表
     * @param userId 关注者用户ID
     * @param followType 关注类型（可选）
     * @param pageNo 页码
     * @param pageSize 每页数量
     * @return 关注列表
     */
    public Map<String, Object> getFollowingList(String userId, String followType, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = followMapper.selectFollowingList(userId, followType, offset, pageSize);
        Integer total = followMapper.selectFollowingListCount(userId, followType);
        return Map.of("list", list, "total", total != null ? total : 0, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260603-获取目标的粉丝列表
     * @param followId 被关注目标ID
     * @param followType 关注类型
     * @param pageNo 页码
     * @param pageSize 每页数量
     * @return 粉丝列表
     */
    public Map<String, Object> getFollowersList(String followId, String followType, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = followMapper.selectFollowersList(followId, followType, offset, pageSize);
        Integer total = followMapper.selectFollowersListCount(followId, followType);
        return Map.of("list", list, "total", total != null ? total : 0, "pageNo", pageNo, "pageSize", pageSize);
    }

    // ==================== 统计数量 ====================

    /**
     * 20260603-获取用户的关注数
     * @param userId 关注者用户ID
     * @return 关注数量
     */
    public int getFollowingCount(String userId) {
        Integer count = followMapper.selectFollowingCount(userId);
        return count != null ? count : 0;
    }

    /**
     * 20260603-获取目标的粉丝数
     * @param followId 被关注目标ID
     * @param followType 关注类型
     * @return 粉丝数量
     */
    public int getFollowersCount(String followId, String followType) {
        Integer count = followMapper.selectFollowersCount(followId, followType);
        return count != null ? count : 0;
    }

    /**
     * 20260603-获取关注/粉丝统计信息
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
