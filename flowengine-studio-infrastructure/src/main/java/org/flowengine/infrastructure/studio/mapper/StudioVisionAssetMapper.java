package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.studio.persistence.StudioVisionAssetPO;

/** Studio 视觉复刻受管资产 Mapper（STUDIO-AI-21）。 */
@Mapper
public interface StudioVisionAssetMapper extends BaseMapper<StudioVisionAssetPO> {
}
