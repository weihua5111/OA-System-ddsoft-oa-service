package org.flowengine.infrastructure.avue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.avue.persistence.AvueFieldMigrationPO;

/**
 * G1 迁移执行记录 Mapper
 */
@Mapper
public interface AvueFieldMigrationMapper extends BaseMapper<AvueFieldMigrationPO> {
}
