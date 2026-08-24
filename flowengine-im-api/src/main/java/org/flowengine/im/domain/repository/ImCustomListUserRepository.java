package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImCustomListUser;

import java.util.List;
import java.util.Optional;

/**
 * ImCustomListUser Repository
 *
 * @author 陈伟华
 */
public interface ImCustomListUserRepository {

    /**
     * Find all members of a custom list.
     */
    List<ImCustomListUser> findByCustomListId(String customListId);

    /**
     * Find member by ID.
     */
    Optional<ImCustomListUser> findById(Long id);

    /**
     * Find member by custom list ID and user ID.
     */
    Optional<ImCustomListUser> findByCustomListIdAndUserId(String customListId, Long userId);

    /**
     * Check if user exists in custom list.
     */
    boolean existsByCustomListIdAndUserId(String customListId, Long userId);

    /**
     * Save a member.
     */
    ImCustomListUser save(ImCustomListUser member);

    /**
     * Update a member.
     */
    ImCustomListUser update(ImCustomListUser member);

    /**
     * Delete member by ID (logical delete).
     */
    void deleteById(Long id);

    /**
     * Delete member by custom list ID and user ID (logical delete).
     */
    void deleteByCustomListIdAndUserId(String customListId, Long userId);

    /**
     * Count members in a custom list.
     */
    int countByCustomListId(String customListId);
}
