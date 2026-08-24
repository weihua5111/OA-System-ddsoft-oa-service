package org.flowengine.newscollect.domain.model.newscollect.repository;

import org.flowengine.newscollect.domain.model.newscollect.entity.NewsSolutionTab;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for NewsSolutionTab domain entity
 */
public interface NewsSolutionTabRepository {

    /**
     * Save or update a tab
     */
    NewsSolutionTab save(NewsSolutionTab tab);

    /**
     * Find by ID
     */
    Optional<NewsSolutionTab> findById(Long id);

    /**
     * Find tabs by solution ID
     */
    List<NewsSolutionTab> findBySolutionId(Long newsSolutionId);

    /**
     * Find root tabs of a solution
     */
    List<NewsSolutionTab> findRootTabs(Long newsSolutionId);

    /**
     * Find child tabs by parent ID
     */
    List<NewsSolutionTab> findByParentId(Long parentId);

    /**
     * Delete logically by ID
     */
    void logicalDeleteById(Long id);

    /**
     * Update sort order
     */
    void updateSort(Long id, Integer sort);
}
