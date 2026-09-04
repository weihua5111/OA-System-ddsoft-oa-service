package org.flowengine.admin.domain.model.community.repository;

import org.flowengine.admin.domain.model.community.entity.MicroblogLikeEntity;

import java.util.List;
import java.util.Optional;

/**
 * 微博点赞仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义微博点赞的数据访问接口
 */
public interface MicroblogLikeRepository {

    /**
     * 根据ID查询点赞记录
     * 
     * @param id 点赞记录ID
     * @return 点赞记录实体
     */
    Optional<MicroblogLikeEntity> findById(Long id);

    /**
     * 根据微博ID和用户ID查询点赞记录
     * 
     * @param microblogId 微博ID
     * @param userId 用户ID
     * @return 点赞记录实体
     */
    Optional<MicroblogLikeEntity> findByMicroblogIdAndUserId(Long microblogId, Long userId);

    /**
     * 根据微博ID查询点赞列表
     * 
     * @param microblogId 微博ID
     * @return 点赞记录列表
     */
    List<MicroblogLikeEntity> findByMicroblogId(Long microblogId);

    /**
     * 统计微博点赞数量
     * 
     * @param microblogId 微博ID
     * @return 点赞数量
     */
    Long countByMicroblogId(Long microblogId);

    /**
     * 保存点赞记录
     * 
     * @param entity 点赞记录实体
     * @return 保存后的ID
     */
    Long save(MicroblogLikeEntity entity);

    /**
     * 更新点赞记录
     * 
     * @param entity 点赞记录实体
     * @return 是否更新成功
     */
    boolean update(MicroblogLikeEntity entity);

    /**
     * 根据ID删除点赞记录
     * 
     * @param id 点赞记录ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 取消点赞（根据微博ID和用户ID）
     * 
     * @param microblogId 微博ID
     * @param userId 用户ID
     * @return 是否删除成功
     */
    boolean deleteByMicroblogIdAndUserId(Long microblogId, Long userId);

    /**
     * 检查用户是否已点赞
     * 
     * @param microblogId 微博ID
     * @param userId 用户ID
     * @return 是否已点赞
     */
    boolean existsByMicroblogIdAndUserId(Long microblogId, Long userId);
}
