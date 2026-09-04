package org.flowengine.admin.domain.model.community.repository;

import org.flowengine.admin.domain.model.community.entity.QuestionCollectEntity;

import java.util.List;
import java.util.Optional;

/**
 * 问答收藏仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义问答收藏的数据访问接口
 */
public interface QuestionCollectRepository {

    /**
     * 根据ID查询收藏记录
     * 
     * @param id 收藏记录ID
     * @return 收藏记录实体
     */
    Optional<QuestionCollectEntity> findById(Long id);

    /**
     * 根据问题ID和用户ID查询收藏记录
     * 
     * @param questionId 问题ID
     * @param userId 用户ID
     * @return 收藏记录实体
     */
    Optional<QuestionCollectEntity> findByQuestionIdAndUserId(Long questionId, Long userId);

    /**
     * 根据问题ID查询收藏列表
     * 
     * @param questionId 问题ID
     * @return 收藏记录列表
     */
    List<QuestionCollectEntity> findByQuestionId(Long questionId);

    /**
     * 根据用户ID查询收藏列表
     * 
     * @param userId 用户ID
     * @return 收藏记录列表
     */
    List<QuestionCollectEntity> findByUserId(Long userId);

    /**
     * 统计问题收藏数量
     * 
     * @param questionId 问题ID
     * @return 收藏数量
     */
    Long countByQuestionId(Long questionId);

    /**
     * 保存收藏记录
     * 
     * @param entity 收藏记录实体
     * @return 保存后的ID
     */
    Long save(QuestionCollectEntity entity);

    /**
     * 更新收藏记录
     * 
     * @param entity 收藏记录实体
     * @return 是否更新成功
     */
    boolean update(QuestionCollectEntity entity);

    /**
     * 根据ID删除收藏记录
     * 
     * @param id 收藏记录ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 取消收藏（根据问题ID和用户ID）
     * 
     * @param questionId 问题ID
     * @param userId 用户ID
     * @return 是否删除成功
     */
    boolean deleteByQuestionIdAndUserId(Long questionId, Long userId);

    /**
     * 检查用户是否已收藏
     * 
     * @param questionId 问题ID
     * @param userId 用户ID
     * @return 是否已收藏
     */
    boolean existsByQuestionIdAndUserId(Long questionId, Long userId);
}
