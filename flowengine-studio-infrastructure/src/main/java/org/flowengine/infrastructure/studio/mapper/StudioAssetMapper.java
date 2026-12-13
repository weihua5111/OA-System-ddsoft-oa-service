package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.studio.persistence.StudioAssetPO;

/**
 * Studio 素材 Mapper
 *
 */
@Mapper
public interface StudioAssetMapper extends BaseMapper<StudioAssetPO> {
}
