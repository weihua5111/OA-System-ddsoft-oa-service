package org.flowengine.answer.domain.repository;

import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaComment;

/**
 * 评论仓储接口。
 * 20261126-chenweihua：实现在 infrastructure.repository.impl（Task 4）。
 */
public interface CommentRepository {

    int insert(QaComment c);

    int softDeleteById(Long id);

    int softDeleteByTarget(String targetType, Long targetId);

    /** question 评论 + 该问题所有回答的评论（实现侧先查回答 ids 再批量软删） */
    int softDeleteByQuestionId(Long questionId);

    PageResult<QaComment> pageByTarget(String targetType, Long targetId, int pageNum, int pageSize);

    QaComment selectById(Long id);
}
