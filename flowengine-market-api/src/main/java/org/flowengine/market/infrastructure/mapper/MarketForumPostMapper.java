package org.flowengine.market.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.market.infrastructure.persistence.MarketForumPostPO;

/**
 * 论坛帖子Mapper
 * <p>
 * 高性能优化：
 * - 分页查询
 * - 原子递增回复数（高并发防超卖）
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MarketForumPostMapper extends BaseMapper<MarketForumPostPO> {

    /**
     * 分页查询帖子列表
     *
     * @param category 帖子分类
     * @param page     分页对象
     * @return 分页结果
     */
    IPage<MarketForumPostPO> selectPageByCategory(@Param("category") String category, Page<MarketForumPostPO> page);

    /**
     * 原子递增回复数
     * <p>
     * 高并发优化：使用 COALESCE 防止 NULL 值
     * </p>
     *
     * @param id 帖子ID
     * @return 影响行数
     */
    @Update("UPDATE market_forum_post SET reply_count = COALESCE(reply_count, 0) + 1 WHERE id = #{id}")
    int incrementReplyCount(@Param("id") String id);
}
