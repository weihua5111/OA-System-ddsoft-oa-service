package org.flowengine.newscollect.domain.model.newscollect.repository;

import org.flowengine.newscollect.domain.model.newscollect.entity.NewsCollectNode;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for NewsCollectNode domain entity
 */
public interface NewsCollectNodeRepository {

    /**
     * Save or update a node
     */
    NewsCollectNode save(NewsCollectNode node);

    /**
     * Find by ID
     */
    Optional<NewsCollectNode> findById(Long id);

    /**
     * Find children by parent ID
     */
    List<NewsCollectNode> findByParentId(Long parentId);

    /**
     * Find all nodes by collection ID
     */
    List<NewsCollectNode> findByNewsCollectId(Long newsCollectId);

    /**
     * Find all root nodes of a collection
     */
    List<NewsCollectNode> findRootNodes(Long newsCollectId);

    /**
     * Find all tree structure of a collection
     */
    List<NewsCollectNode> findTreeByNewsCollectId(Long newsCollectId);

    /**
     * Delete logically by ID
     */
    void logicalDeleteById(Long id);

    /**
     * Update sort order
     */
    void updateSort(Long id, Integer sort);

    /**
     * Count children of a node
     */
    long countChildren(Long parentId);
}
