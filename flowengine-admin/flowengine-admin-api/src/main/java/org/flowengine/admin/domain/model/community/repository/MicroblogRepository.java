package org.flowengine.admin.domain.model.community.repository;

import org.flowengine.admin.domain.model.community.entity.MicroblogEntity;

import java.util.Optional;

/**
 * 微博仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义微博的持久化操作接口
 */
public interface MicroblogRepository {

    /**
     * 根据ID查询微博
     * 
     * @param id 微博ID
     * @return 微博实体
     */
    Optional<MicroblogEntity> findById(Long id);

    /**
     * 保存微博
     * 
     * @param entity 微博实体
     * @return 保存后的微博实体
     */
    MicroblogEntity save(MicroblogEntity entity);

    /**
     * 更新微博
     * 
     * @param entity 微博实体
     * @return 是否更新成功
     */
    boolean updateById(MicroblogEntity entity);

    /**
     * 根据ID删除微博
     * 
     * @param id 微博ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);
}
