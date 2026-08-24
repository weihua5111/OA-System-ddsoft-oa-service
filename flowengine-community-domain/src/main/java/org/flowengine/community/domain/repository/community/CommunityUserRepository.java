package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.CommunityUser;

import java.util.Optional;

/**
 * 社区用户仓储接口
 */
public interface CommunityUserRepository {

    /**
     * 根据ID查询社区用户信息
     */
    Optional<CommunityUser> findById(Long id);

    /**
     * 根据用户ID查询社区用户信息
     */
    Optional<CommunityUser> findByUserId(String userId);

    /**
     * 保存社区用户信息
     */
    CommunityUser save(CommunityUser userInfo);

    /**
     * 删除社区用户信息
     */
    int deleteById(Long id);

    /**
     * 原子递增关注数
     */
    int incrementFollowCount(String userId);

    /**
     * 原子递减关注数
     */
    int decrementFollowCount(String userId);

    /**
     * 原子递增粉丝数
     */
    int incrementFansCount(String userId);

    /**
     * 原子递减粉丝数
     */
    int decrementFansCount(String userId);

    /**
     * 原子递增文章数
     */
    int incrementArticleCount(String userId);

    /**
     * 原子递增点赞数
     */
    int incrementLikeCount(String userId);

    /**
     * 原子递增评论数
     */
    int incrementCommentCount(String userId);
}
