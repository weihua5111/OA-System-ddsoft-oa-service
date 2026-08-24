package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.community.entity.QuestionCollectEntity;

/**
 * 问题收藏Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface QuestionCollectMapper extends BaseMapper<QuestionCollectEntity> {

    /**
     * 检查是否已收藏
     */
    QuestionCollectEntity selectByQuestionIdAndUserId(@Param("questionId") Long questionId, @Param("userId") Long userId);

    /**
     * 统计收藏数量
     */
    Integer selectCountByQuestionId(@Param("questionId") Long questionId);
}
