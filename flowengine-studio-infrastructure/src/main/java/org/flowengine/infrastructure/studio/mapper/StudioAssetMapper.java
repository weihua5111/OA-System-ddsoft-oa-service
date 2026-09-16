package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.studio.domain.model.entity.StudioAsset;

/**
 * Studio 素材 Mapper
 *
 * @author chenweihua
 */
@Mapper
public interface StudioAssetMapper extends BaseMapper<StudioAsset> {
}
