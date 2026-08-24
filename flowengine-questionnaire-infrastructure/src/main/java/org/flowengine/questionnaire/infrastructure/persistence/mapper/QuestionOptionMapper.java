package org.flowengine.questionnaire.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.questionnaire.infrastructure.persistence.po.QuestionOptionPO;

/**
 * 选项 Mapper
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Mapper
public interface QuestionOptionMapper extends BaseMapper<QuestionOptionPO> {
}