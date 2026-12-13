package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.studio.persistence.StudioFolderPO;

/**
 * Studio 画布文件夹 Mapper
 *
 */
@Mapper
public interface StudioFolderMapper extends BaseMapper<StudioFolderPO> {
}
