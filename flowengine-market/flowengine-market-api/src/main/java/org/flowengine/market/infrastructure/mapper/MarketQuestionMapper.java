package org.flowengine.market.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.market.infrastructure.persistence.MarketQuestionPO;

/**
 * 问答问题Mapper
 * <p>
 * 包含原子递增操作（高并发优化）
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MarketQuestionMapper extends BaseMapper<MarketQuestionPO> {

    /**
     * 原子递增阅读数
     */
    @Update("UPDATE market_question SET read_count = COALESCE(read_count, 0) + 1 WHERE id = #{id}")
    int incrementReadCount(@Param("id") String id);

    /**
     * 原子递增点赞数
     */
    @Update("UPDATE market_question SET like_count = COALESCE(like_count, 0) + 1 WHERE id = #{id}")
    int incrementLikeCount(@Param("id") String id);

    /**
     * 原子递减点赞数
     */
    @Update("UPDATE market_question SET like_count = GREATEST(COALESCE(like_count, 0) - 1, 0) WHERE id = #{id}")
    int decrementLikeCount(@Param("id") String id);

    /**
     * 原子递增回答数
     */
    @Update("UPDATE market_question SET answer_count = COALESCE(answer_count, 0) + 1 WHERE id = #{id}")
    int incrementAnswerCount(@Param("id") String id);
}
