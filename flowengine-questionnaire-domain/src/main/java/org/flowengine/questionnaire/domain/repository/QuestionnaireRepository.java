package org.flowengine.questionnaire.domain.repository;

import org.flowengine.domain.port.IRepository;
import org.flowengine.questionnaire.domain.model.questionnaire.aggregate.Questionnaire;
import org.flowengine.questionnaire.domain.model.questionnaire.aggregate.QuestionnaireResponse;

import java.util.List;

/**
 * 问卷仓储接口
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
public interface QuestionnaireRepository extends IRepository<Questionnaire, String> {

    /**
     * 根据分类查询问卷列表
     *
     * @param categoryId 分类ID
     * @return 问卷列表
     */
    List<Questionnaire> findByCategoryId(String categoryId);

    /**
     * 根据状态查询问卷列表
     *
     * @param status 问卷状态
     * @return 问卷列表
     */
    List<Questionnaire> findByStatus(Integer status);

    /**
     * 统计某分类下的问卷数量
     *
     * @param categoryId 分类ID
     * @return 问卷数量
     */
    Long countByCategoryId(String categoryId);
}