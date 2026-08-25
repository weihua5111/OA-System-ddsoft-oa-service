package org.flowengine.market.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.market.infrastructure.persistence.MarketWikiEntryPO;

/**
 * 百科词条Mapper
 * <p>
 * 包含原子递增/递减操作（高并发优化）
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MarketWikiEntryMapper extends BaseMapper<MarketWikiEntryPO> {

    /**
     * 原子递增阅读数
     */
    @Update("UPDATE market_wiki_entry SET read_count = COALESCE(read_count, 0) + 1 WHERE id = #{id}")
    int incrementReadCount(@Param("id") String id);

    /**
     * 原子递增收藏数
     */
    @Update("UPDATE market_wiki_entry SET favorite_count = COALESCE(favorite_count, 0) + 1 WHERE id = #{id}")
    int incrementFavoriteCount(@Param("id") String id);

    /**
     * 原子递减收藏数
     */
    @Update("UPDATE market_wiki_entry SET favorite_count = GREATEST(COALESCE(favorite_count, 0) - 1, 0) WHERE id = #{id}")
    int decrementFavoriteCount(@Param("id") String id);

    /**
     * 原子递增点赞数
     */
    @Update("UPDATE market_wiki_entry SET like_count = COALESCE(like_count, 0) + 1 WHERE id = #{id}")
    int incrementLikeCount(@Param("id") String id);
}
