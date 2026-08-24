package org.flowengine.configuration.infrastructure.configuration.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.configuration.domain.model.configuration.entity.AppIcon;

import java.util.List;

/**
 * 20260328-陈伟华-应用图标 Mapper 接口
 */
@Mapper
public interface AppIconMapper extends BaseMapper<AppIcon> {

    /**
     * 查询应用图标列表
     */
    List<AppIcon> selectList(@Param("icon") AppIcon icon);
}
