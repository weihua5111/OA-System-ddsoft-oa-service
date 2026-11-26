package org.flowengine.answer.domain.repository;

import org.flowengine.answer.domain.entity.QaQuestionTag;

import java.util.List;

/**
 * 问题-标签关联仓储接口。
 * 20261126-chenweihua：实现在 infrastructure.repository.impl（Task 4）。
 * 编辑问题时先 softDeleteByQuestionId 再 insertBatch 全量重建（≤5 个标签，代价可忽略）。
 */
public interface QuestionTagRepository {

    int insertBatch(Long questionId, List<Long> tagIds);

    int softDeleteByQuestionId(Long questionId);

    List<Long> selectTagIdsByQuestionId(Long questionId);

    /** 列表页批量组装标签：一次查回本页全部问题的关联，禁 N+1 */
    List<QaQuestionTag> selectByQuestionIds(List<Long> questionIds);
}
