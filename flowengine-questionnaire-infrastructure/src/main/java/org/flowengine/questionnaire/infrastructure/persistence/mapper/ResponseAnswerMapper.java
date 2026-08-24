package org.flowengine.questionnaire.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.questionnaire.infrastructure.persistence.po.ResponseAnswerPO;

/**
 * 答题记录 Mapper
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Mapper
public interface ResponseAnswerMapper extends BaseMapper<ResponseAnswerPO> {
}