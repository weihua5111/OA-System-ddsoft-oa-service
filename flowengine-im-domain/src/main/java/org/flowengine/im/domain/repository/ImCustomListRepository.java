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
     *
     * @return list of all custom lists
     */
    List<ImCustomList> findAll();

    /**
     * Find custom list by id.
     *
     * @param id the list id
     * @return optional containing the custom list
     */
    Optional<ImCustomList> findById(String id);

    /**
     * Save a new custom list.
     *
     * @param list the list to save
     * @return the saved custom list
     */
    ImCustomList save(ImCustomList list);

    /**
     * Update an existing custom list.
     *
     * @param list the list to update
     * @return the updated custom list
     */
    ImCustomList update(ImCustomList list);

    /**
     * Delete custom list by id.
     *
     * @param id the list id
     */
    void deleteById(String id);

    /**
     * Find all custom lists by user ID.
     *
     * @param userId the user id
     * @return list of custom lists
     */
    List<ImCustomList> findByUserId(Long userId);

    /**
     * Find custom list by custom list ID.
     *
     * @param customListId the custom list id
     * @return optional containing the custom list
     */
    Optional<ImCustomList> findByCustomListId(String customListId);

    /**
     * Check if custom list name exists for user.
     *
     * @param userId the user id
     * @param listName the list name
     * @return true if exists
     */
    boolean existsByUserIdAndListName(Long userId, String listName);

    /**
     * Check if custom list name exists for user, excluding a specific ID.
     *
     * @param userId the user id
     * @param listName the list name
     * @param excludeId the id to exclude
     * @return true if exists
     */
    boolean existsByUserIdAndListNameExcludingId(Long userId, String listName, String excludeId);
}
