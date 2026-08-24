package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.business.entity.SysIconCollection;

/**
 * 图标收藏Mapper
 */
@Mapper
public interface SysIconCollectionMapper extends BaseMapper<SysIconCollection> {

    @Select("SELECT * FROM sys_icon_collection WHERE del_flag = 0 AND user_id = #{userId} AND icon_id = #{iconId}")
    SysIconCollection selectByUserAndIcon(@Param("userId") Long userId, @Param("iconId") Long iconId);
}
