package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.pm.domain.model.entity.PmRule;
import org.apache.ibatis.annotations.Mapper;

/** pm_rule Mapper（ */
@Mapper
public interface PmRuleMapper extends BaseMapper<PmRule> {
}
