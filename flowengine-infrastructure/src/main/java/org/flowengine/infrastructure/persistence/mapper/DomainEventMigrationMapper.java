package org.flowengine.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.persistence.po.DomainEventMigrationPO;

/**
 * 新增：事件版本迁移记录 Mapper
 *
 */
@Mapper
public interface DomainEventMigrationMapper extends BaseMapper<DomainEventMigrationPO> {
}
