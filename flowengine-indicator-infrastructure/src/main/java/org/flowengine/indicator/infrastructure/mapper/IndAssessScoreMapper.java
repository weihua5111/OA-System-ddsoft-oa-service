package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndAssessScorePO;

/**
 * 20261115-chenweihua
 * 考核评分 Mapper（ind_assess_score）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndAssessScoreMapper extends BaseMapper<IndAssessScorePO> {
}
