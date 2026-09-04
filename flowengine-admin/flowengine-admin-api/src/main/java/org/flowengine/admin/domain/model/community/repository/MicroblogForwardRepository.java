package org.flowengine.admin.domain.model.community.repository;

import org.flowengine.admin.domain.model.community.entity.MicroblogForwardEntity;

import java.util.List;
import java.util.Optional;

/**
 * 微博转发仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义微博转发的数据访问接口
 */
public interface MicroblogForwardRepository {

    /**
     * 根据ID查询转发记录
     * 
     * @param id 转发记录ID
     * @return 转发记录实体
     */
    Optional<MicroblogForwardEntity> findById(Long id);

    /**
     * 根据原微博ID查询转发列表
     * 
     * @param originalId 原微博ID
     * @return 转发记录列表
     */
    List<MicroblogForwardEntity> findByOriginalId(Long originalId);

    /**
     * 根据转发微博ID查询转发记录
     * 
     * @param forwardId 转发微博ID
     * @return 转发记录实体
     */
    Optional<MicroblogForwardEntity> findByForwardId(Long forwardId);

    /**
     * 根据用户ID查询转发列表
     * 
     * @param userId 用户ID
     * @return 转发记录列表
     */
    List<MicroblogForwardEntity> findByUserId(Long userId);

    /**
     * 统计微博转发数量
     * 
     * @param originalId 原微博ID
     * @return 转发数量
     */
    Long countByOriginalId(Long originalId);

    /**
     * 保存转发记录
     * 
     * @param entity 转发记录实体
     * @return 保存后的ID
     */
    Long save(MicroblogForwardEntity entity);

    /**
     * 更新转发记录
     * 
     * @param entity 转发记录实体
     * @return 是否更新成功
     */
    boolean update(MicroblogForwardEntity entity);

    /**
     * 根据ID删除转发记录
     * 
     * @param id 转发记录ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 根据原微博ID删除所有转发记录
     * 
     * @param originalId 原微博ID
     * @return 是否删除成功
     */
    boolean deleteByOriginalId(Long originalId);

    /**
     * 检查用户是否已转发
     * 
     * @param originalId 原微博ID
     * @param userId 用户ID
     * @return 是否已转发
     */
    boolean existsByOriginalIdAndUserId(Long originalId, Long userId);
}
