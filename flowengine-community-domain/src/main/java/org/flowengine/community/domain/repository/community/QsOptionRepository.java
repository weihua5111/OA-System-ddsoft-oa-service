package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.QsOption;

import java.util.List;
import java.util.Optional;

/**
 * 问卷选项仓储接口
 */
public interface QsOptionRepository {

    /**
     * 根据ID查询选项
     */
    Optional<QsOption> findById(Long id);

    /**
     * 根据题目ID查询选项列表
     */
    List<QsOption> findByQuestionId(Long questionId);

    /**
     * 保存选项
     */
    QsOption save(QsOption option);

    /**
     * 批量保存选项
     */
    int batchSave(List<QsOption> options);

    /**
     * 删除选项
     */
    int deleteById(Long id);

    /**
     * 根据题目ID删除选项
     */
    int deleteByQuestionId(Long questionId);

    /**
     * 原子递增选择次数
     */
    int incrementSelectCount(Long id);
}
