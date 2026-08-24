package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.business.entity.SysPersonnel;

import java.util.List;

/**
 * 人员工资Mapper
 */
@Mapper
public interface SysPersonnelMapper extends BaseMapper<SysPersonnel> {

    @Select("SELECT * FROM sys_personnel WHERE del_flag = 0 AND year = #{year} AND month = #{month} ORDER BY name")
    List<SysPersonnel> selectByYearMonth(@Param("year") String year, @Param("month") String month);

    @Select("SELECT * FROM sys_personnel WHERE del_flag = 0 AND state = '1' ORDER BY year DESC, month DESC")
    List<SysPersonnel> selectPublished();

    @Select("SELECT * FROM sys_personnel WHERE del_flag = 0 ORDER BY create_time DESC")
    List<SysPersonnel> selectAll();
}
