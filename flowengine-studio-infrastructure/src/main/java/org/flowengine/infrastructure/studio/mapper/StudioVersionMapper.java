package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.studio.persistence.StudioVersionPO;

/**
 * Studio 版本快照 Mapper
 *
 */
@Mapper
public interface StudioVersionMapper extends BaseMapper<StudioVersionPO> {
}
