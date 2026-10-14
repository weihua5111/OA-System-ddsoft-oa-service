package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.opinion.Opinion;

import java.util.List;

/**
 * 审批意见仓储接口（domain 端口）。
 *
 * <p>20261014-A0-2 第 6 批新增：把 OpinionApplicationService 对
 * infrastructure OpinionPO/OpinionMapper 的依赖收敛为领域语义，
 * 出参用领域模型 {@link Opinion}。只放当前真正被调用的方法。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface OpinionRepository {

    /** 新增审批意见，返回落库后的领域对象。 */
    Opinion save(Opinion opinion);

    /** 更新审批意见（按 opinionId 更新）。 */
    void update(Opinion opinion);

    /** 根据意见ID查询。 */
    Opinion findByOpinionId(String opinionId);

    /** 根据主键ID查询。 */
    Opinion findById(Long id);

    /** 查询某实例下的意见列表。 */
    List<Opinion> findByInstId(String instId);

    /** 查询某步骤下的意见列表。 */
    List<Opinion> findByStepId(String stepId);

    /** 更新意见评分，返回影响行数。 */
    int updateScore(String opinionId, Integer score, String scoreUserId);
}
