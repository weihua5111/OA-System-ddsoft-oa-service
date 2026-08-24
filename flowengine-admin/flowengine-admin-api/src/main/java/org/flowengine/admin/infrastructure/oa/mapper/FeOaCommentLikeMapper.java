package org.flowengine.admin.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.oa.entity.FeOaCommentLikeEntity;

/**
 * OA评论点赞Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface FeOaCommentLikeMapper extends BaseMapper<FeOaCommentLikeEntity> {

    /**
     * 检查用户是否已点赞
     */
    FeOaCommentLikeEntity selectByCommentAndUser(@Param("commentId") String commentId, @Param("userId") Long userId);

    /**
     * 统计评论点赞数
     */
    long countByCommentId(@Param("commentId") String commentId);
}
