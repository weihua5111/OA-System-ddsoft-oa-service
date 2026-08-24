package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.business.entity.StyleConfig;

import java.util.List;

/**
 * 样式配置 Mapper 接口
 *
 * @author ChenWeihua
 */
@Mapper
public interface StyleConfigMapper extends BaseMapper<StyleConfig> {

    /**
     * 根据配置类型查询
     */
    List<StyleConfig> selectByConfigType(@Param("configType") String configType);

    /**
     * 查询已启用的配置
     */
    List<StyleConfig> selectEnabled();

    /**
     * 根据用户ID查询生效的样式配置
     */
    List<StyleConfig> selectByUserId(@Param("userId") Long userId);

    /**
     * 根据部门ID查询生效的样式配置
     */
    List<StyleConfig> selectByDeptId(@Param("deptId") Long deptId);

    /**
     * 根据角色ID查询生效的样式配置
     */
    List<StyleConfig> selectByRoleId(@Param("roleId") Long roleId);
}
