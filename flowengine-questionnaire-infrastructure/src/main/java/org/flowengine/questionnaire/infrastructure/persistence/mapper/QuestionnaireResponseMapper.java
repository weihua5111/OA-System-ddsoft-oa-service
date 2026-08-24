package org.flowengine.questionnaire.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.questionnaire.infrastructure.persistence.po.QuestionnaireResponsePO;

/**
 * 问卷响应 Mapper
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Mapper
public interface QuestionnaireResponseMapper extends BaseMapper<QuestionnaireResponsePO> {
}