package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.business.entity.SysIcon;

import java.util.List;

/**
 * 图标Mapper
 */
@Mapper
public interface SysIconMapper extends BaseMapper<SysIcon> {

    @Select("SELECT * FROM sys_icon WHERE del_flag = '0' AND operation = #{operation} ORDER BY sort")
    List<SysIcon> selectByOperation(@Param("operation") String operation);

    @Select("SELECT * FROM sys_icon WHERE del_flag = '0' AND status = '0' AND operation = 'system' ORDER BY sort")
    List<SysIcon> selectSystemIcons();

    @Select("SELECT * FROM sys_icon WHERE del_flag = '0' AND status = '0' ORDER BY sort")
    List<SysIcon> selectAllActive();

    @Select("SELECT DISTINCT category FROM sys_icon WHERE del_flag = '0' AND status = '0' AND category IS NOT NULL AND category != '' ORDER BY category")
    List<String> selectCategories();
}
