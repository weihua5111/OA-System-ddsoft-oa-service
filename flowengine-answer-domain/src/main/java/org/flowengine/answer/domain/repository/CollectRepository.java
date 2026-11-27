package org.flowengine.answer.domain.repository;

import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaCollect;

import java.util.List;
import java.util.Set;

/**
 * 收藏仓储接口。
 * 20261126-chenweihua：实现在 infrastructure.repository.impl（Task 4）。
 * (user_id, question_id) 局部唯一防重复收藏。
 */
public interface CollectRepository {

    boolean exists(Long userId, Long questionId);

    /** 原子幂等插入（ON CONFLICT DO NOTHING）：true=本次插入成功，false=已收藏 */
    boolean insertIfAbsent(QaCollect c);

    int softDelete(Long userId, Long questionId);

    /** 我的收藏分页 */
    PageResult<QaCollect> pageByUser(Long userId, int pageNum, int pageSize);

    /** 问题删除级联软删其全部收藏记录 */
    int softDeleteByQuestionId(Long questionId);

    /**
     * 批量查当前用户已收藏的问题 id 集合：列表页组装 collected 标记用，禁 N+1（Task 6 消费）。
     * questionIds 为空时返回空集合。
     */
    Set<Long> selectCollectedQuestionIds(Long userId, List<Long> questionIds);
}
