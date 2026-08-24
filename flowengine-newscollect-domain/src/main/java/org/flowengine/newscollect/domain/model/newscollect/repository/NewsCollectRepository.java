package org.flowengine.newscollect.domain.model.newscollect.repository;

import org.flowengine.newscollect.domain.model.newscollect.entity.NewsCollect;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for NewsCollect domain entity
 */
public interface NewsCollectRepository {

    /**
     * Save or update a news collect
     */
    NewsCollect save(NewsCollect newsCollect);

    /**
     * Find by ID
     */
    Optional<NewsCollect> findById(Long id);

    /**
     * Find all root collections (parent_id = 0)
     */
    List<NewsCollect> findAllRoot();

    /**
     * Find by delete flag
     */
    List<NewsCollect> findByDeleteFlag(Integer deleteFlag);

    /**
     * Delete logically by ID
     */
    void logicalDeleteById(Long id);

    /**
     * Update sort order
     */
    void updateSort(Long id, Integer sort);

    /**
     * Count all non-deleted records
     */
    long countAll();
}
