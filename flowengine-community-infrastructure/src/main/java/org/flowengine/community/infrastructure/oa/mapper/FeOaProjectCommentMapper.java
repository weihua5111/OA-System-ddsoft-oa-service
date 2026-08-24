package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectCommentPO;

import java.util.List;

/**
 * OA项目评论Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface FeOaProjectCommentMapper extends BaseMapper<FeOaProjectCommentPO> {

    /**
     * 根据项目ID查询评论列表
     */
    List<FeOaProjectCommentPO> selectByProjectId(@Param("projectId") String projectId);

    /**
     * 根据阶段ID查询评论列表
     */
    List<FeOaProjectCommentPO> selectByStageId(@Param("stageId") String stageId);

    /**
     * 查询顶级评论(无父评论)
     */
    List<FeOaProjectCommentPO> selectTopLevelComments(@Param("projectId") String projectId);

    /**
     * 根据父评论ID查询回复列表
     */
    List<FeOaProjectCommentPO> selectByParentId(@Param("parentId") String parentId);

    /**
     * 更新点赞数
     */
    int updateLikeCount(@Param("id") String id, @Param("likeCount") Integer likeCount);
}
