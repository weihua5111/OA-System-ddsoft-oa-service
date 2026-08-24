package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.Comment;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 评论仓储接口
 */
public interface CommentRepository {

    Optional<Comment> findById(Long id);

    /**
     * 分页查询文章的一级评论列表
     */
    List<Map<String, Object>> findByArticleId(String articleId, String auditStatus, int offset, int limit);

    /**
     * 统计文章的评论数量
     */
    int countByArticleId(String articleId, String auditStatus);

    /**
     * 分页查询回复列表
     */
    List<Map<String, Object>> findReplyList(String replyId, int offset, int limit);

    /**
     * 统计回复数量
     */
    int countReply(String replyId);

    /**
     * 查询顶级评论列表
     */
    List<Comment> findTopLevelByArticleId(Long articleId, int pageNo, int pageSize);

    Comment save(Comment comment);

    void deleteById(Long id);

    /**
     * 批量更新审核状态
     */
    int batchAudit(List<Long> ids, String auditStatus, String auditorId);
}
