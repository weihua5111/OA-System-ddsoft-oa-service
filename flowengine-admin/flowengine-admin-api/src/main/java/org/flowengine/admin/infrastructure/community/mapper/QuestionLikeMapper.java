package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.community.entity.QuestionLikeEntity;

/**
 * 问题点赞Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface QuestionLikeMapper extends BaseMapper<QuestionLikeEntity> {

    /**
     * 检查是否已点赞
     */
    QuestionLikeEntity selectByQuestionIdAndUserId(@Param("questionId") Long questionId, @Param("userId") Long userId);

    /**
     * 统计点赞数量
     */
    Integer selectCountByQuestionId(@Param("questionId") Long questionId);
}
