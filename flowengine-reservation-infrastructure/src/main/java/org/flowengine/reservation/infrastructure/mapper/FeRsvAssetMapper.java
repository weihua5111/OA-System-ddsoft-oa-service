package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvAssetPO;

/**
 * 资产 Mapper。
 * 20261007-chenweihua：资产表结构简单（无 jsonb 列），条件构造器已覆盖全部查询形态。
 */
@Mapper
public interface FeRsvAssetMapper extends BaseMapper<FeRsvAssetPO> {
}