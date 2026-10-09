package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvServiceAreaPO;

/**
 * 服务范围（地理围栏） Mapper。
 * 20261007-chenweihua：districtCodes 与 polygonGeojson 两列 jsonb
 * 由实体上的 {@code @TableField(typeHandler = JsonbTypeHandler.class)} 处理，无需手写 XML。
 */
@Mapper
public interface FeRsvServiceAreaMapper extends BaseMapper<FeRsvServiceAreaPO> {
}