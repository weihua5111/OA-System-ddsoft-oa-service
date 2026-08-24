package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImCustomList;

import java.util.List;
import java.util.Optional;

/**
 * ImCustomList Repository
 *
 * @author 陈伟华
 */
public interface ImCustomListRepository {

    /**
     * Find all custom lists.
     */
    List<ImCustomList> findAll();

    /**
     * Find all custom lists by user ID.
     */
    List<ImCustomList> findByUserId(Long userId);

    /**
     * Find custom list by ID.
     */
    Optional<ImCustomList> findById(String id);

    /**
     * Find custom list by custom list ID.
     */
    Optional<ImCustomList> findByCustomListId(String customListId);

    /**
     * Save a new custom list.
     */
    ImCustomList save(ImCustomList list);

    /**
     * Update an existing custom list.
     */
    ImCustomList update(ImCustomList list);

    /**
     * Delete custom list by ID.
     */
    void deleteById(String id);

    /**
     * Check if custom list name exists for user.
     */
    boolean existsByUserIdAndListName(Long userId, String listName);

    /**
     * Check if custom list name exists for user, excluding a specific ID.
     */
    boolean existsByUserIdAndListNameExcludingId(Long userId, String listName, String excludeId);
}
