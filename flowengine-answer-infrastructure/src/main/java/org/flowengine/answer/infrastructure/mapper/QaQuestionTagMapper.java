package org.flowengine.answer.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.answer.infrastructure.persistence.QaQuestionTagPO;

/**
 * 问题-标签关联 Mapper。
 * 20261126-chenweihua：纯 CRUD，无非平凡 SQL——条件查询全走 LambdaQueryWrapper，无 XML。
 */
@Mapper
public interface QaQuestionTagMapper extends BaseMapper<QaQuestionTagPO> {
}
