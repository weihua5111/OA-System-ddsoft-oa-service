package org.flowengine.questionnaire.domain.repository;

import org.flowengine.domain.port.IRepository;
import org.flowengine.questionnaire.domain.model.questionnaire.aggregate.QuestionnaireResponse;

import java.util.List;

/**
 * 问卷响应仓储接口
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
public interface QuestionnaireResponseRepository extends IRepository<QuestionnaireResponse, String> {

    /**
     * 根据问卷ID查询响应列表
     *
     * @param questionnaireId 问卷ID
     * @return 响应列表
     */
    List<QuestionnaireResponse> findByQuestionnaireId(String questionnaireId);

    /**
     * 根据用户ID查询响应列表
     *
     * @param userId 用户ID
     * @return 响应列表
     */
    List<QuestionnaireResponse> findByUserId(String userId);

    /**
     * 统计某问卷的响应数量
     *
     * @param questionnaireId 问卷ID
     * @return 响应数量
     */
    Long countByQuestionnaireId(String questionnaireId);

    /**
     * 判断用户是否已提交过问卷
     *
     * @param questionnaireId 问卷ID
     * @param userId 用户ID
     * @return 是否已提交
     */
    boolean existsByQuestionnaireIdAndUserId(String questionnaireId, String userId);
}