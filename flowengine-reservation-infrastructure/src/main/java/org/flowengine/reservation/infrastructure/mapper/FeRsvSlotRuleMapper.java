package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvSlotRulePO;

/**
 * 时段规则 Mapper。
 * jsonb 列（sessions/repeatWhen）由实体上的
 * {@code @TableField(typeHandler = JsonbTypeHandler.class)} 处理，无需手写 XML。
 */
public interface FeRsvSlotRuleMapper extends BaseMapper<FeRsvSlotRulePO> {
}
