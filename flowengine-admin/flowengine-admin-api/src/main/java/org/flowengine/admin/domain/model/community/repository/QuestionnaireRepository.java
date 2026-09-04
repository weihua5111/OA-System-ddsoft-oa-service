package org.flowengine.admin.domain.model.community.repository;

import org.flowengine.admin.domain.model.community.entity.QuestionnaireEntity;

import java.util.Optional;

/**
 * 问卷仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义问卷的持久化操作接口
 */
public interface QuestionnaireRepository {

    /**
     * 根据ID查询问卷
     * 
     * @param id 问卷ID
     * @return 问卷实体
     */
    Optional<QuestionnaireEntity> findById(Long id);

    /**
     * 保存问卷
     * 
     * @param entity 问卷实体
     * @return 保存后的问卷实体
     */
    QuestionnaireEntity save(QuestionnaireEntity entity);

    /**
     * 更新问卷
     * 
     * @param entity 问卷实体
     * @return 是否更新成功
     */
    boolean updateById(QuestionnaireEntity entity);

    /**
     * 根据ID删除问卷
     * 
     * @param id 问卷ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);
}
