package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.business.entity.ProjectTaskConfig;

import java.util.List;

/**
 * 项目任务配置 Mapper 接口
 *
 * @author ChenWeihua
 */
@Mapper
public interface ProjectTaskConfigMapper extends BaseMapper<ProjectTaskConfig> {

    /**
     * 根据配置类型查询
     */
    List<ProjectTaskConfig> selectByConfigType(@Param("configType") String configType);

    /**
     * 查询已启用的配置
     */
    List<ProjectTaskConfig> selectEnabled();

    /**
     * 根据用户ID查询生效的配置
     */
    List<ProjectTaskConfig> selectByUserId(@Param("userId") Long userId);

    /**
     * 根据部门ID查询生效的配置
     */
    List<ProjectTaskConfig> selectByDeptId(@Param("deptId") Long deptId);
}
