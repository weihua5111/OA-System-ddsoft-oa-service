package org.flowengine.admin.domain.model.community.repository;

import org.flowengine.admin.domain.model.community.entity.QuestionnaireQuestionEntity;

import java.util.List;
import java.util.Optional;

/**
 * 问卷题目仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义问卷题目的数据访问接口
 */
public interface QuestionnaireQuestionRepository {

    /**
     * 根据ID查询问卷题目
     * 
     * @param id 题目ID
     * @return 问卷题目实体
     */
    Optional<QuestionnaireQuestionEntity> findById(Long id);

    /**
     * 根据问卷ID查询题目列表
     * 
     * @param questionnaireId 问卷ID
     * @return 题目列表
     */
    List<QuestionnaireQuestionEntity> findByQuestionnaireId(Long questionnaireId);

    /**
     * 统计问卷的题目数量
     * 
     * @param questionnaireId 问卷ID
     * @return 题目数量
     */
    Integer countByQuestionnaireId(Long questionnaireId);

    /**
     * 保存问卷题目
     * 
     * @param entity 问卷题目实体
     * @return 保存后的ID
     */
    Long save(QuestionnaireQuestionEntity entity);

    /**
     * 更新问卷题目
     * 
     * @param entity 问卷题目实体
     * @return 是否更新成功
     */
    boolean update(QuestionnaireQuestionEntity entity);

    /**
     * 根据ID删除问卷题目
     * 
     * @param id 题目ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 根据问卷ID删除所有题目
     * 
     * @param questionnaireId 问卷ID
     * @return 是否删除成功
     */
    boolean deleteByQuestionnaireId(Long questionnaireId);

    /**
     * 批量保存问卷题目
     * 
     * @param entities 问卷题目实体列表
     * @return 是否保存成功
     */
    boolean saveBatch(List<QuestionnaireQuestionEntity> entities);
}
