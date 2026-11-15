package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndRuleTemplatePO;

/**
 * 20261115-chenweihua
 * 预警规则模板 Mapper（ind_rule_template）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndRuleTemplateMapper extends BaseMapper<IndRuleTemplatePO> {
}
