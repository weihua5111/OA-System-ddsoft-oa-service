package org.flowengine.admin.domain.model.community.repository;

import org.flowengine.admin.domain.model.community.entity.CollectedWorksLikeEntity;

import java.util.List;
import java.util.Optional;

/**
 * 作品集点赞仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义作品集点赞的数据访问接口
 */
public interface CollectedWorksLikeRepository {

    /**
     * 根据ID查询点赞记录
     * 
     * @param id 点赞记录ID
     * @return 点赞记录实体
     */
    Optional<CollectedWorksLikeEntity> findById(Long id);

    /**
     * 根据作品集ID和用户ID查询点赞记录
     * 
     * @param worksId 作品集ID
     * @param userId 用户ID
     * @return 点赞记录实体
     */
    Optional<CollectedWorksLikeEntity> findByWorksIdAndUserId(Long worksId, Long userId);

    /**
     * 根据作品集ID查询点赞列表
     * 
     * @param worksId 作品集ID
     * @return 点赞记录列表
     */
    List<CollectedWorksLikeEntity> findByWorksId(Long worksId);

    /**
     * 统计作品集点赞数量
     * 
     * @param worksId 作品集ID
     * @return 点赞数量
     */
    Long countByWorksId(Long worksId);

    /**
     * 保存点赞记录
     * 
     * @param entity 点赞记录实体
     * @return 保存后的ID
     */
    Long save(CollectedWorksLikeEntity entity);

    /**
     * 更新点赞记录
     * 
     * @param entity 点赞记录实体
     * @return 是否更新成功
     */
    boolean update(CollectedWorksLikeEntity entity);

    /**
     * 根据ID删除点赞记录
     * 
     * @param id 点赞记录ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 取消点赞（根据作品集ID和用户ID）
     * 
     * @param worksId 作品集ID
     * @param userId 用户ID
     * @return 是否删除成功
     */
    boolean deleteByWorksIdAndUserId(Long worksId, Long userId);

    /**
     * 检查用户是否已点赞
     * 
     * @param worksId 作品集ID
     * @param userId 用户ID
     * @return 是否已点赞
     */
    boolean existsByWorksIdAndUserId(Long worksId, Long userId);
}
