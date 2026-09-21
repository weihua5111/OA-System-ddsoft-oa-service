package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.studio.domain.model.entity.StudioFolder;

/**
 * Studio 画布文件夹 Mapper
 *
 * @author chenweihua
 */
@Mapper
public interface StudioFolderMapper extends BaseMapper<StudioFolder> {
}
