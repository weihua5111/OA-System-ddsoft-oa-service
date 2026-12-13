package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmRulePO;
import org.apache.ibatis.annotations.Mapper;

/** pm_rule Mapper（ */
@Mapper
public interface PmRuleMapper extends BaseMapper<PmRulePO> {
}
