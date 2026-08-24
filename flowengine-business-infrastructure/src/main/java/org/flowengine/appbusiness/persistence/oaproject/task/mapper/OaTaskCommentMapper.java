package org.flowengine.appbusiness.persistence.oaproject.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.appbusiness.persistence.oaproject.task.po.OaTaskCommentPO;

import java.util.List;

/**
 * OA任务评论Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskCommentMapper extends BaseMapper<OaTaskCommentPO> {

    /**
     * 分页查询任务评论
     */
    IPage<OaTaskCommentPO> selectCommentPage(Page<OaTaskCommentPO> page, @Param("taskId") Long taskId);

    /**
     * 查询任务的所有评论（树形结构）
     */
    List<OaTaskCommentPO> selectCommentTree(@Param("taskId") Long taskId);

    /**
     * 查询顶级评论（无置顶评论）
     */
    List<OaTaskCommentPO> selectRootComments(@Param("taskId") Long taskId);

    /**
     * 根据父评论ID查询回复
     */
    List<OaTaskCommentPO> selectReplies(@Param("parentId") Long parentId);

    /**
     * 查询用户的评论
     */
    List<OaTaskCommentPO> selectCommentsByUserId(@Param("userId") Long userId);

    /**
     * 统计任务的评论数
     */
    Long countByTaskId(@Param("taskId") Long taskId);

    /**
     * 增加点赞数
     */
    int incrementLikeNum(@Param("id") Long id);

    /**
     * 减少点赞数
     */
    int decrementLikeNum(@Param("id") Long id);

    /**
     * 批量删除评论（逻辑删除）
     */
    int batchDelete(@Param("ids") List<Long> ids);
}
