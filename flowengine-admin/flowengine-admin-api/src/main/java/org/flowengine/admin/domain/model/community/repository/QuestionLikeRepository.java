package org.flowengine.admin.domain.model.community.repository;

import org.flowengine.admin.domain.model.community.entity.QuestionLikeEntity;

import java.util.List;
import java.util.Optional;

/**
 * 问答点赞仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义问答点赞的数据访问接口
 */
public interface QuestionLikeRepository {

    /**
     * 根据ID查询点赞记录
     * 
     * @param id 点赞记录ID
     * @return 点赞记录实体
     */
    Optional<QuestionLikeEntity> findById(Long id);

    /**
     * 根据问题ID和用户ID查询点赞记录
     * 
     * @param questionId 问题ID
     * @param userId 用户ID
     * @return 点赞记录实体
     */
    Optional<QuestionLikeEntity> findByQuestionIdAndUserId(Long questionId, Long userId);

    /**
     * 根据问题ID查询点赞列表
     * 
     * @param questionId 问题ID
     * @return 点赞记录列表
     */
    List<QuestionLikeEntity> findByQuestionId(Long questionId);

    /**
     * 统计问题点赞数量
     * 
     * @param questionId 问题ID
     * @return 点赞数量
     */
    Long countByQuestionId(Long questionId);

    /**
     * 保存点赞记录
     * 
     * @param entity 点赞记录实体
     * @return 保存后的ID
     */
    Long save(QuestionLikeEntity entity);

    /**
     * 更新点赞记录
     * 
     * @param entity 点赞记录实体
     * @return 是否更新成功
     */
    boolean update(QuestionLikeEntity entity);

    /**
     * 根据ID删除点赞记录
     * 
     * @param id 点赞记录ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 取消点赞（根据问题ID和用户ID）
     * 
     * @param questionId 问题ID
     * @param userId 用户ID
     * @return 是否删除成功
     */
    boolean deleteByQuestionIdAndUserId(Long questionId, Long userId);

    /**
     * 检查用户是否已点赞
     * 
     * @param questionId 问题ID
     * @param userId 用户ID
     * @return 是否已点赞
     */
    boolean existsByQuestionIdAndUserId(Long questionId, Long userId);
}
