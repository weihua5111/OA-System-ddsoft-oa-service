package org.flowengine.answer.domain.repository;

import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaComment;

import java.util.List;

/**
 * 评论仓储接口。
 * 20261126-chenweihua：实现在 infrastructure.repository.impl（Task 4）。
 */
public interface CommentRepository {

    int insert(QaComment c);

    /**
     * 批量取未删除评论：pageComments 回查被回复评论作者用，禁 N+1（Task 8 消费）。
     * ids 为空时返回空列表；返回顺序不保证，调用方按 id 建 Map。
     */
    List<QaComment> selectByIds(List<Long> ids);

    int softDeleteById(Long id);

    int softDeleteByTarget(String targetType, Long targetId);

    /** question 评论 + 该问题所有回答的评论（实现侧先查回答 ids 再批量软删） */
    int softDeleteByQuestionId(Long questionId);

    PageResult<QaComment> pageByTarget(String targetType, Long targetId, int pageNum, int pageSize);

    QaComment selectById(Long id);
}
