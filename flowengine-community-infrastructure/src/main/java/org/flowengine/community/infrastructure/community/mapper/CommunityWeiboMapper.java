package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.CommunityWeiboPO;

/**
 * 微博/微播 Mapper
 * 对应表 community_weibo
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CommunityWeiboMapper extends BaseMapper<CommunityWeiboPO> {

    /**
     * 分页查询微博列表（公开/工作微博，全部可见）
     */
    IPage<CommunityWeiboPO> selectWeiboPublicPage(
            Page<?> page,
            @Param("keyword") String keyword,
            @Param("topicId") String topicId,
            @Param("userId") String userId,
            @Param("status") String status);

    /**
     * 分页查询我的微博（只看自己）
     */
    IPage<CommunityWeiboPO> selectWeiboMyPage(
            Page<?> page,
            @Param("userId") String userId,
            @Param("keyword") String keyword,
            @Param("status") String status);

    /**
     * 根据ID查询微博详情
     */
    CommunityWeiboPO selectWeiboDetailById(@Param("id") Long id);

    /**
     * 查询用户微博数量
     */
    int countByUserId(@Param("userId") String userId);

    /**
     * 增加点赞数（原子递增）
     */
    int incrementLikeCount(@Param("id") Long id);

    /**
     * 减少点赞数（原子递减）
     */
    int decrementLikeCount(@Param("id") Long id);

    /**
     * 增加评论数（原子递增）
     */
    int incrementCommentCount(@Param("id") Long id);

    /**
     * 增加转发数（原子递增）
     */
    int incrementForwardCount(@Param("id") Long id);

    /**
     * 增加阅读数（异步）
     */
    int incrementReadCount(@Param("id") Long id);

    /**
     * 逻辑删除微博
     */
    int deleteWeibo(@Param("id") Long id, @Param("userId") String userId);
}
