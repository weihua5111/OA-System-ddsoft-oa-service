package org.flowengine.market.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.market.infrastructure.persistence.MarketForumReplyPO;

import java.util.List;

/**
 * 论坛回复Mapper
 * <p>
 * 高性能优化：
 * - 分页查询
 * - 原子递增点赞数（高并发防超卖）
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MarketForumReplyMapper extends BaseMapper<MarketForumReplyPO> {

    /**
     * 分页查询回复列表
     *
     * @param postId 帖子ID
     * @param page   分页对象
     * @return 分页结果
     */
    IPage<MarketForumReplyPO> selectPageByPostId(@Param("postId") String postId, Page<MarketForumReplyPO> page);

    /**
     * 查询回复列表（不分页）
     *
     * @param postId 帖子ID
     * @return 回复列表
     */
    @Select("SELECT id, post_id, content, user_id, like_count, create_time, update_time, del_flag FROM market_forum_reply WHERE post_id = #{postId} ORDER BY create_time ASC")
    List<MarketForumReplyPO> selectByPostId(@Param("postId") String postId);

    /**
     * 原子递增点赞数
     * <p>
     * 高并发优化：使用 COALESCE 防止 NULL 值
     * </p>
     *
     * @param id 回复ID
     * @return 影响行数
     */
    @Update("UPDATE market_forum_reply SET like_count = COALESCE(like_count, 0) + 1 WHERE id = #{id}")
    int incrementLikeCount(@Param("id") String id);
}
