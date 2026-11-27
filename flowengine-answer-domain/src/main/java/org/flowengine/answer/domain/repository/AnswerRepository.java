package org.flowengine.answer.domain.repository;

import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaAnswer;

import java.util.List;

/**
 * 回答仓储接口。
 * 20261126-chenweihua：实现在 infrastructure.repository.impl（Task 4）。
 * clearAccepted/markAccepted 配对支撑「采纳更换」：先清旧再立新，同事务由应用层保证。
 */
public interface AnswerRepository {

    QaAnswer selectById(Long id);

    int insert(QaAnswer a);

    int updateContent(QaAnswer a);

    /** 同题同作者的有效回答数（一人一答守卫，防重复发布刷积分） */
    long countByQuestionAndAuthor(Long questionId, Long authorId);

    int softDeleteById(Long id);

    /** 问题删除级联软删其全部回答 */
    int softDeleteByQuestionId(Long questionId);

    /** 清该问题下所有回答的 is_accepted（更换采纳第一步） */
    int clearAccepted(Long questionId);

    /** 置该回答 is_accepted='1' */
    int markAccepted(Long answerId);

    int incrLikeCount(Long id, int delta);

    /** 详情页回答分页：is_accepted DESC, like_count DESC, create_time ASC（采纳置顶） */
    PageResult<QaAnswer> pageByQuestion(Long questionId, int pageNum, int pageSize);

    /** 我的回答分页 */
    PageResult<QaAnswer> pageByAuthor(Long authorId, int pageNum, int pageSize);

    List<QaAnswer> selectByQuestionId(Long questionId);
}
