package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectStagePO;

import java.util.List;

/**
 * OA项目阶段Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface FeOaProjectStageMapper extends BaseMapper<FeOaProjectStagePO> {

    /**
     * 根据项目ID查询阶段列表
     */
    List<FeOaProjectStagePO> selectByProjectId(@Param("projectId") String projectId);

    /**
     * 根据父阶段ID查询子阶段列表
     */
    List<FeOaProjectStagePO> selectByParentStageId(@Param("parentStageId") String parentStageId);

    /**
     * 查询项目树形结构阶段
     */
    List<FeOaProjectStagePO> selectStageTree(@Param("projectId") String projectId);

    /**
     * 更新阶段进度
     */
    int updateStageProgress(@Param("id") String id, @Param("progress") Integer progress);

    /**
     * 删除项目所有阶段
     */
    int deleteByProjectId(@Param("projectId") String projectId);
}
