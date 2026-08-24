package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.business.entity.CheckInConfig;

import java.util.List;

/**
 * 考勤配置Mapper接口
 */
@Mapper
public interface CheckInConfigMapper extends BaseMapper<CheckInConfig> {

    /**
     * 查询所有考勤配置
     */
    @Select("SELECT * FROM sys_checkin_config WHERE del_flag = 0 ORDER BY sort")
    List<CheckInConfig> selectAll();

    /**
     * 根据配置类型查询
     */
    @Select("SELECT * FROM sys_checkin_config WHERE del_flag = 0 AND config_type = #{configType} ORDER BY sort")
    List<CheckInConfig> selectByConfigType(@Param("configType") String configType);

    /**
     * 查询已启用的配置
     */
    @Select("SELECT * FROM sys_checkin_config WHERE del_flag = 0 AND enabled = '1' ORDER BY sort")
    List<CheckInConfig> selectEnabled();

    /**
     * 根据ID查询
     */
    @Select("SELECT * FROM sys_checkin_config WHERE id = #{id} AND del_flag = 0")
    CheckInConfig selectById(@Param("id") Long id);

    /**
     * 逻辑删除
     */
    @Update("UPDATE sys_checkin_config SET del_flag = 1 WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
