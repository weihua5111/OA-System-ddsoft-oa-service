package org.flowengine.appbusiness.persistence.oaproject.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.appbusiness.persistence.oaproject.project.po.ProjectCommentPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 项目评论Mapper
 * 
 * @author 陈伟华
 * @since 2026-03-30
 */
@Repository
public interface ProjectCommentMapper extends BaseMapper<ProjectCommentPO> {

    /**
     * 查询项目评论列表
     */
    List<ProjectCommentPO> selectCommentListByProjectId(@Param("projectId") Long projectId);

    /**
     * 插入评论
     */
    int insertComment(@Param("comment") ProjectCommentPO comment);

    /**
     * 更新评论
     */
    int updateComment(@Param("comment") ProjectCommentPO comment);

    /**
     * 删除评论
     */
    int deleteComment(@Param("id") Long id);

    /**
     * 增加点赞数
     */
    int incrementLikeCount(@Param("id") Long id);
}
