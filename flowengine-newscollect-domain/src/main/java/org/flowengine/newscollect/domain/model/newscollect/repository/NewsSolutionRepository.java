package org.flowengine.newscollect.domain.model.newscollect.repository;

import org.flowengine.newscollect.domain.model.newscollect.entity.NewsSolution;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for NewsSolution domain entity
 */
public interface NewsSolutionRepository {

    /**
     * Save or update a solution
     */
    NewsSolution save(NewsSolution solution);

    /**
     * Find by ID
     */
    Optional<NewsSolution> findById(Long id);

    /**
     * Find all non-deleted solutions
     */
    List<NewsSolution> findAll();

    /**
     * Find top/featured solutions
     */
    List<NewsSolution> findTopSolutions();

    /**
     * Find by column dictionary ID
     */
    List<NewsSolution> findByColumnDictId(String columnDictId);

    /**
     * Delete logically by ID
     */
    void logicalDeleteById(Long id);

    /**
     * Count all non-deleted records
     */
    long countAll();
}
