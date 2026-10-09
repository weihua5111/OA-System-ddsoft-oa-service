package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvServicePO;

/**
 * 服务定义 Mapper。
 * 20261007-chenweihua：jsonb 列（visibleScope）由实体上的
 * {@code @TableField(typeHandler = JsonbTypeHandler.class)} 处理，
 * 增删改查全部走 BaseMapper 自动方法，不需要手写 XML。
 * 此前门户配置需为九个 jsonb 列逐列写 ::jsonb cast，漏一个整条语句失败，
 * TypeHandler 把这类错误从源头消除。
 */
public interface FeRsvServiceMapper extends BaseMapper<FeRsvServicePO> {
}
