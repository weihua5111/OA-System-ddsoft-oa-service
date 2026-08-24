package org.flowengine.newscollect.domain.model.newscollect.repository;

import org.flowengine.newscollect.domain.model.newscollect.entity.NewsSolutionTheme;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for NewsSolutionTheme domain entity
 */
public interface NewsSolutionThemeRepository {

    /**
     * Save or update a theme
     */
    NewsSolutionTheme save(NewsSolutionTheme theme);

    /**
     * Find by ID
     */
    Optional<NewsSolutionTheme> findById(Long id);

    /**
     * Find all non-deleted themes
     */
    List<NewsSolutionTheme> findAll();

    /**
     * Find by column dictionary ID
     */
    List<NewsSolutionTheme> findByColumnDictId(String columnDictId);

    /**
     * Delete logically by ID
     */
    void logicalDeleteById(Long id);

    /**
     * Count all non-deleted records
     */
    long countAll();
}
