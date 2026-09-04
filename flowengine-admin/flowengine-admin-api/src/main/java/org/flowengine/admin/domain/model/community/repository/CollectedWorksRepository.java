package org.flowengine.admin.domain.model.community.repository;

import org.flowengine.admin.domain.model.community.entity.CollectedWorksEntity;

import java.util.Optional;

/**
 * 作品集仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义作品集的持久化操作接口
 */
public interface CollectedWorksRepository {

    /**
     * 根据ID查询作品集
     * 
     * @param id 作品集ID
     * @return 作品集实体
     */
    Optional<CollectedWorksEntity> findById(Long id);

    /**
     * 保存作品集
     * 
     * @param entity 作品集实体
     * @return 保存后的作品集实体
     */
    CollectedWorksEntity save(CollectedWorksEntity entity);

    /**
     * 更新作品集
     * 
     * @param entity 作品集实体
     * @return 是否更新成功
     */
    boolean updateById(CollectedWorksEntity entity);

    /**
     * 根据ID删除作品集
     * 
     * @param id 作品集ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);
}
