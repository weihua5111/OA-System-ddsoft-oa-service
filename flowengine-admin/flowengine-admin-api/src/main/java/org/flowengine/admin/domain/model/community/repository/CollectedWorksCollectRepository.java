package org.flowengine.admin.domain.model.community.repository;

import org.flowengine.admin.domain.model.community.entity.CollectedWorksCollectEntity;

import java.util.List;
import java.util.Optional;

/**
 * 作品集收藏仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义作品集收藏的数据访问接口
 */
public interface CollectedWorksCollectRepository {

    /**
     * 根据ID查询收藏记录
     * 
     * @param id 收藏记录ID
     * @return 收藏记录实体
     */
    Optional<CollectedWorksCollectEntity> findById(Long id);

    /**
     * 根据作品集ID和用户ID查询收藏记录
     * 
     * @param worksId 作品集ID
     * @param userId 用户ID
     * @return 收藏记录实体
     */
    Optional<CollectedWorksCollectEntity> findByWorksIdAndUserId(Long worksId, Long userId);

    /**
     * 根据作品集ID查询收藏列表
     * 
     * @param worksId 作品集ID
     * @return 收藏记录列表
     */
    List<CollectedWorksCollectEntity> findByWorksId(Long worksId);

    /**
     * 根据用户ID查询收藏列表
     * 
     * @param userId 用户ID
     * @return 收藏记录列表
     */
    List<CollectedWorksCollectEntity> findByUserId(Long userId);

    /**
     * 统计作品集收藏数量
     * 
     * @param worksId 作品集ID
     * @return 收藏数量
     */
    Long countByWorksId(Long worksId);

    /**
     * 保存收藏记录
     * 
     * @param entity 收藏记录实体
     * @return 保存后的ID
     */
    Long save(CollectedWorksCollectEntity entity);

    /**
     * 更新收藏记录
     * 
     * @param entity 收藏记录实体
     * @return 是否更新成功
     */
    boolean update(CollectedWorksCollectEntity entity);

    /**
     * 根据ID删除收藏记录
     * 
     * @param id 收藏记录ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 取消收藏（根据作品集ID和用户ID）
     * 
     * @param worksId 作品集ID
     * @param userId 用户ID
     * @return 是否删除成功
     */
    boolean deleteByWorksIdAndUserId(Long worksId, Long userId);

    /**
     * 检查用户是否已收藏
     * 
     * @param worksId 作品集ID
     * @param userId 用户ID
     * @return 是否已收藏
     */
    boolean existsByWorksIdAndUserId(Long worksId, Long userId);
}
