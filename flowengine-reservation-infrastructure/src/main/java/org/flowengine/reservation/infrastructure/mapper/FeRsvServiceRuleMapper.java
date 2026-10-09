package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvServiceRulePO;

/**
 * 服务规则 Mapper。
 * 20261007-chenweihua：jsonb 列（reminderConfig）由实体上的
 * {@code @TableField(typeHandler = JsonbTypeHandler.class)} 处理，无需手写 XML。
 */
public interface FeRsvServiceRuleMapper extends BaseMapper<FeRsvServiceRulePO> {
}
