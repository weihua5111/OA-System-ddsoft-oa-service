package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.business.entity.CustomProgram;

import java.util.List;

/**
 * 自定义应用Mapper接口
 */
@Mapper
public interface CustomProgramMapper extends BaseMapper<CustomProgram> {

    /**
     * 查询所有自定义应用
     */
    @Select("SELECT * FROM sys_custom_program WHERE del_flag = 0 ORDER BY sort")
    List<CustomProgram> selectAll();

    /**
     * 查询可见的应用
     */
    @Select("SELECT * FROM sys_custom_program WHERE del_flag = 0 AND visible = '1' ORDER BY sort")
    List<CustomProgram> selectVisible();

    /**
     * 根据应用类型查询
     */
    @Select("SELECT * FROM sys_custom_program WHERE del_flag = 0 AND app_type = #{appType} ORDER BY sort")
    List<CustomProgram> selectByAppType(@Param("appType") String appType);

    /**
     * 根据应用分组查询
     */
    @Select("SELECT * FROM sys_custom_program WHERE del_flag = 0 AND group_name = #{groupName} ORDER BY sort")
    List<CustomProgram> selectByGroupName(@Param("groupName") String groupName);

    /**
     * 根据ID查询
     */
    @Select("SELECT * FROM sys_custom_program WHERE id = #{id} AND del_flag = 0")
    CustomProgram selectById(@Param("id") Long id);

    /**
     * 根据编码查询
     */
    @Select("SELECT * FROM sys_custom_program WHERE code = #{code} AND del_flag = 0 LIMIT 1")
    CustomProgram selectByCode(@Param("code") String code);

    /**
     * 逻辑删除
     */
    @Update("UPDATE sys_custom_program SET del_flag = 1 WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
