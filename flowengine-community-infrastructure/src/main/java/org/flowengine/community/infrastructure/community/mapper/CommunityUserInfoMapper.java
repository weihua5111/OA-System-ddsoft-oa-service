package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.CommunityUserInfoPO;

/**
 * 社区用户信息Mapper
 */
@Mapper
public interface CommunityUserInfoMapper extends BaseMapper<CommunityUserInfoPO> {

    CommunityUserInfoPO selectByUserId(@Param("userId") String userId);

    /** 原子递增关注数 */
    int incrementFollowCount(@Param("userId") String userId);

    /** 原子递减关注数 */
    int decrementFollowCount(@Param("userId") String userId);

    /** 原子递增粉丝数 */
    int incrementFansCount(@Param("userId") String userId);

    /** 原子递减粉丝数 */
    int decrementFansCount(@Param("userId") String userId);

    /** 原子递增文章数 */
    int incrementArticleCount(@Param("userId") String userId);

    /** 原子递增点赞数 */
    int incrementLikeCount(@Param("userId") String userId);

    /** 原子递增评论数 */
    int incrementCommentCount(@Param("userId") String userId);
}
