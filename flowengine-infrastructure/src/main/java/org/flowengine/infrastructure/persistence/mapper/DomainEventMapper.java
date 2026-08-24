package org.flowengine.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.persistence.po.DomainEventPO;

/**
 * 20260409-ChenWeihua-新增：领域事件 Mapper
 *
 * @author ChenWeihua
 */
@Mapper
public interface DomainEventMapper extends BaseMapper<DomainEventPO> {
}
