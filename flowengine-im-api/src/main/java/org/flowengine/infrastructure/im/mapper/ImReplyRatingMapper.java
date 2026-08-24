package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.infrastructure.im.po.ImReplyRatingPO;

import java.math.BigDecimal;

/**
 * ImReplyRating Mapper
 *
 * @author ChenWeihua
 * @date 2026-05-10
 * 
 * 注意：XML 中已定义 checkUserRated, countLikes, countDislikes, sumScore, countRatings
 */
@Mapper
public interface ImReplyRatingMapper extends BaseMapper<ImReplyRatingPO> {

    /**
     * 检查用户是否已评价（使用 XML 定义）
     */
    int checkUserRated(@Param("userId") Long userId, @Param("targetType") String targetType, @Param("targetId") String targetId);

    /**
     * 获取目标的总点赞数（使用 XML 定义）
     */
    int countLikes(@Param("targetType") String targetType, @Param("targetId") String targetId);

    /**
     * 获取目标的总反对数（使用 XML 定义）
     */
    int countDislikes(@Param("targetType") String targetType, @Param("targetId") String targetId);

    /**
     * 获取目标的总评分次数（使用 XML 定义）
     */
    int countRatings(@Param("targetType") String targetType, @Param("targetId") String targetId);

    /**
     * 获取目标的总评分（使用 XML 定义）
     */
    BigDecimal sumScore(@Param("targetType") String targetType, @Param("targetId") String targetId);

    @Update("UPDATE im_reply_content SET like_count = #{likeCount}, dislike_count = #{dislikeCount}, total_score = #{totalScore}, rating_count = #{ratingCount}, update_time = NOW() WHERE content_id = #{targetId}")
    int updateRatingStats(@Param("targetId") String targetId,
                          @Param("likeCount") int likeCount,
                          @Param("dislikeCount") int dislikeCount,
                          @Param("totalScore") BigDecimal totalScore,
                          @Param("ratingCount") int ratingCount);

    default ImReplyRatingPO selectByUserAndTarget(@Param("userId") Long userId,
                                                   @Param("targetType") String targetType,
                                                   @Param("targetId") String targetId) {
        LambdaQueryWrapper<ImReplyRatingPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImReplyRatingPO::getUserId, userId)
               .eq(ImReplyRatingPO::getTargetType, targetType)
               .eq(ImReplyRatingPO::getTargetId, targetId)
               .eq(ImReplyRatingPO::getDelFlag, 0);
        return selectOne(wrapper);
    }
}
