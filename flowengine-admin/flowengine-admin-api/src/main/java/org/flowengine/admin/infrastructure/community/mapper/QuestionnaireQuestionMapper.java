package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.community.entity.QuestionnaireQuestionEntity;

/**
 * 问卷题目Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface QuestionnaireQuestionMapper extends BaseMapper<QuestionnaireQuestionEntity> {

    /**
     * 查询问卷的题目数量
     */
    Integer selectCountByQuestionnaireId(@Param("questionnaireId") Long questionnaireId);
}
