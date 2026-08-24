package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskCommentPO;

import java.util.List;

/**
 * OA任务评论Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskCommentMapper extends BaseMapper<OaTaskCommentPO> {

    /**
     * 分页查询任务评论列表
     */
    IPage<OaTaskCommentPO> selectTaskCommentPage(Page<?> page, @Param("taskId") String taskId);

    /**
     * 查询任务评论列表(不分页)
     */
    List<OaTaskCommentPO> selectTaskCommentList(@Param("taskId") String taskId);

    /**
     * 查询评论详情(含回复)
     */
    OaTaskCommentPO selectCommentDetail(@Param("id") String id);

    /**
     * 查询顶级评论(无父评论)
     */
    List<OaTaskCommentPO> selectTopLevelComments(@Param("taskId") String taskId);

    /**
     * 根据父ID查询回复
     */
    List<OaTaskCommentPO> selectRepliesByParentId(@Param("parentId") String parentId);

    /**
     * 统计评论点赞数
     */
    int countLikes(@Param("commentId") String commentId);

    /**
     * 更新点赞数
     */
    int updateLikeNum(@Param("id") String id, @Param("likeNum") Integer likeNum);
}
