package org.flowengine.filemanager.domain.model.filemanager.repository;

import java.util.List;
import java.util.Map;

/**
 * 用户关注仓储接口（domain 端口）。
 *
 * <p>application 层通过该端口读写关注关系，不直接依赖 infrastructure 的 Mapper / PO。</p>
 */
public interface UserFollowRepository {

    /** 是否已存在关注记录（用于 follow 幂等判断） */
    boolean exists(String userId, String followType, String followId);

    /** 是否已关注（计数式判定，用于 isFollowing） */
    boolean isFollowing(String userId, String followType, String followId);

    /**
     * 新增关注记录。
     *
     * @return true-插入成功
     */
    boolean add(String userId, String followType, String followId, String userName);

    /** 取消关注，返回是否删除成功 */
    boolean remove(String userId, String followType, String followId);

    /** 统计关注数 */
    int countFollowing(String userId);

    /** 统计粉丝数 */
    int countFollowers(String followId, String followType);

    /** 关注列表（分页） */
    List<Map<String, Object>> followingList(String userId, String followType, int offset, int limit);

    /** 关注列表总数 */
    int followingListCount(String userId, String followType);

    /** 粉丝列表（分页） */
    List<Map<String, Object>> followersList(String followId, String followType, int offset, int limit);

    /** 粉丝列表总数 */
    int followersListCount(String followId, String followType);
}
