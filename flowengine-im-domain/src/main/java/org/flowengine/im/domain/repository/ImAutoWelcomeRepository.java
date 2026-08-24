package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImAutoWelcome;

import java.util.List;

/**
 * ImAutoWelcome Repository
 *
 * @author 陈伟华
 */
public interface ImAutoWelcomeRepository {

    /**
     * Find all auto welcome messages.
     *
     * @return list of all welcome messages
     */
    List<ImAutoWelcome> findAll();

    /**
     * Find all welcome messages by userId where isOpen is true.
     *
     * @param userId the user id
     * @return list of open welcome messages
     */
    List<ImAutoWelcome> findByUserIdAndIsOpen(String userId);

    /**
     * Find welcome message by id.
     *
     * @param id the welcome id
     * @return the welcome message
     */
    ImAutoWelcome findById(String id);

    /**
     * Save a new welcome message.
     *
     * @param welcome the welcome to save
     * @return the saved welcome
     */
    ImAutoWelcome save(ImAutoWelcome welcome);

    /**
     * Update an existing welcome message.
     *
     * @param welcome the welcome to update
     * @return the updated welcome
     */
    ImAutoWelcome update(ImAutoWelcome welcome);

    /**
     * Delete welcome message by id.
     *
     * @param id the welcome id
     */
    void deleteById(String id);
}
