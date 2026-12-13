package org.flowengine.configuration.infrastructure.configuration.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.configuration.domain.model.configuration.entity.AppIcon;
import org.flowengine.configuration.infrastructure.configuration.persistence.AppIconPO;

import java.util.List;

/**
 * 应用图标 Mapper 接口
 */
@Mapper
public interface AppIconMapper extends BaseMapper<AppIconPO> {

    /**
     * 查询应用图标列表
     */
    List<AppIcon> selectList(@Param("icon") AppIcon icon);
}
