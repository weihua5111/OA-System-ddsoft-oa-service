package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.opinion.OpinionScore;

import java.util.List;

/**
 * 意见评分仓储接口（domain 端口）。
 *
 * <p>20261014-A0-2 第 6 批新增：把 OpinionScoreApplicationService 对
 * infrastructure OpinionScorePO/OpinionScoreMapper 的依赖收敛为领域语义，
 * 出参用领域模型 {@link OpinionScore}。只放当前真正被调用的方法。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface OpinionScoreRepository {

    /** 新增评分，返回落库后的领域对象（含生成的ID）。 */
    OpinionScore save(OpinionScore score);

    /** 按主键更新评分。 */
    void update(OpinionScore score);

    /** 根据意见ID查询评分列表。 */
    List<OpinionScore> findByOpinionId(String opinionId);

    /** 查询用户对意见的评分。 */
    OpinionScore findByOpinionIdAndUserId(String opinionId, Long userId);

    /** 根据主键ID查询。 */
    OpinionScore findById(Long id);

    /** 统计意见的平均评分。 */
    Double getAverageScore(String opinionId);

    /** 统计意见的评分数量。 */
    int countByOpinionId(String opinionId);
}
