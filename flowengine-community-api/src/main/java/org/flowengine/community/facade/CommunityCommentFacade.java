package org.flowengine.community.facade;

import org.flowengine.community.facade.dto.CommentDTO;
import org.flowengine.community.facade.dto.CommentQueryDTO;
import org.flowengine.common.result.PageResult;

import java.util.Map;

/**
 * 社区评论防腐层接口
 * <p>
 * 隔离外部依赖，提供稳定的内部接口
 * 封装评论查询、发布、删除等操作
 *
 * @author 陈伟华
 * @date 2026-04-03
 */
public interface CommunityCommentFacade {

    /**
     * 分页查询文章评论列表
     *
     * @param query 查询条件
     * @return 分页结果
     */
    PageResult<CommentDTO> listComments(CommentQueryDTO query);

    /**
     * 根据评论ID查询评论详情
     *
     * @param id 评论ID
     * @return 评论详情
     */
    CommentDTO getCommentById(Long id);

    /**
     * 发布评论
     *
     * @param articleId 文章ID
     * @param replyId 回复ID（顶级评论为空）
     * @param content 评论内容
     * @return 新增的评论ID
     */
    Long publishComment(Long articleId, Long replyId, String content);

    /**
     * 删除评论
     *
     * @param id 评论ID
     * @return 是否成功
     */
    boolean deleteComment(Long id);

    /**
     * 批量删除评论
     *
     * @param ids 评论ID列表
     * @return 删除数量
     */
    int batchDeleteComments(java.util.List<Long> ids);

    /**
     * 审核评论
     *
     * @param ids 评论ID列表
     * @param auditStatus 审核状态
     * @return 审核数量
     */
    int batchAuditComments(java.util.List<Long> ids, String auditStatus);
}
