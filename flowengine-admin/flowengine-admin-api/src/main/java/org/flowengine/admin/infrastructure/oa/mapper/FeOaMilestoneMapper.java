package org.flowengine.admin.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.oa.entity.FeOaMilestoneEntity;

/**
 * OA里程碑Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface FeOaMilestoneMapper extends BaseMapper<FeOaMilestoneEntity> {

    /**
     * 根据项目ID查询里程碑列表
     */
    java.util.List<FeOaMilestoneEntity> selectByProjectId(@Param("projectId") String projectId);
}
