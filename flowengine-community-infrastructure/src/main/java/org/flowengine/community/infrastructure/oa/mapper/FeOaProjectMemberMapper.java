package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectMemberPO;

import java.util.List;

/**
 * OA项目成员Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface FeOaProjectMemberMapper extends BaseMapper<FeOaProjectMemberPO> {

    /**
     * 查询项目成员列表
     */
    List<FeOaProjectMemberPO> selectByProjectId(@Param("projectId") String projectId);

    /**
     * 查询用户参与的项目数量
     */
    long countByUserId(@Param("userId") String userId);

    /**
     * 查询用户在项目中的角色
     */
    FeOaProjectMemberPO selectByProjectAndUser(@Param("projectId") String projectId, @Param("userId") String userId);

    /**
     * 删除项目所有成员
     */
    int deleteByProjectId(@Param("projectId") String projectId);

    /**
     * 批量添加项目成员
     */
    int batchInsert(@Param("list") List<FeOaProjectMemberPO> members);

    /**
     * 根据阶段ID查询项目成员
     */
    List<FeOaProjectMemberPO> selectByStageId(@Param("stageId") String stageId);

    /**
     * 查询用户在项目中的数量
     */
    long countByProjectIdAndUserId(@Param("projectId") String projectId, @Param("userId") String userId);
}
