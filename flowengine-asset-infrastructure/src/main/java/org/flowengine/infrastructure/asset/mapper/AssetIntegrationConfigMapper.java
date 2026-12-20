package org.flowengine.infrastructure.asset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.asset.persistence.AssetIntegrationConfigPO;

@Mapper
public interface AssetIntegrationConfigMapper extends BaseMapper<AssetIntegrationConfigPO> {
}
