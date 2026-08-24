package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaProjectMilestonePO;

import java.util.List;

/**
 * OA项目里程碑Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaProjectMilestoneMapper extends BaseMapper<OaProjectMilestonePO> {

    /**
     * 根据项目ID查询里程碑列表
     */
    List<OaProjectMilestonePO> selectByProjectId(@Param("projectId") String projectId);

    /**
     * 更新里程碑状态
     */
    int updateStatus(@Param("id") String id, @Param("status") String status, @Param("progress") Integer progress);
}
