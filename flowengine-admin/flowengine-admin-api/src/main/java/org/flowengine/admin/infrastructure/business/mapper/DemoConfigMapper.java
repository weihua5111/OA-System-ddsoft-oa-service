package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.business.entity.DemoConfig;

import java.util.List;

/**
 * 演示模式配置Mapper接口
 */
@Mapper
public interface DemoConfigMapper extends BaseMapper<DemoConfig> {

    /**
     * 查询所有演示配置
     */
    @Select("SELECT * FROM sys_demo_config WHERE del_flag = 0 ORDER BY id")
    List<DemoConfig> selectAll();

    /**
     * 查询已启用的演示配置
     */
    @Select("SELECT * FROM sys_demo_config WHERE del_flag = 0 AND enabled = '1' LIMIT 1")
    DemoConfig selectEnabled();

    /**
     * 根据ID查询
     */
    @Select("SELECT * FROM sys_demo_config WHERE id = #{id} AND del_flag = 0")
    DemoConfig selectById(@Param("id") Long id);

    /**
     * 逻辑删除
     */
    @Update("UPDATE sys_demo_config SET del_flag = 1 WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
