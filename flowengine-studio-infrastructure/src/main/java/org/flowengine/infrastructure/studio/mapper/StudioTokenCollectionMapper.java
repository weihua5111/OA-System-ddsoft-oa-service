package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.studio.persistence.StudioTokenCollectionPO;

/**
 * Studio 变量集合 Mapper
 *
 */
@Mapper
public interface StudioTokenCollectionMapper extends BaseMapper<StudioTokenCollectionPO> {
}
