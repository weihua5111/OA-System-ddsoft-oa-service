package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.studio.domain.model.entity.StudioVersion;

/**
 * Studio 版本快照 Mapper
 *
 * @author chenweihua
 */
@Mapper
public interface StudioVersionMapper extends BaseMapper<StudioVersion> {
}
