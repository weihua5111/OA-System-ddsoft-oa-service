package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvSlaPolicyPO;

/**
 * SLA 策略 Mapper。
 * 20261007-chenweihua：jsonb 列（warnTo/escalateTo）由实体上的
 * {@code @TableField(typeHandler = JsonbTypeHandler.class)} 处理，无需手写 XML。
 */
@Mapper
public interface FeRsvSlaPolicyMapper extends BaseMapper<FeRsvSlaPolicyPO> {
}