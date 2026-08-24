package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.business.entity.SysThemeOption;

/**
 * 主题配置Mapper
 */
@Mapper
public interface SysThemeOptionMapper extends BaseMapper<SysThemeOption> {

    @Select("SELECT * FROM sys_theme_option WHERE del_flag = 0 AND user_id = #{userId}")
    SysThemeOption selectByUserId(@Param("userId") Long userId);
}
