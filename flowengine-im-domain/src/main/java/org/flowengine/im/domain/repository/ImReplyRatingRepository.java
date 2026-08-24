package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImReplyRating;

import java.util.Optional;

/**
 * ImReplyRating Repository
 *
 * @author ChenWeihua
 * @date 2026-05-10
 */
public interface ImReplyRatingRepository {

    /**
     * Check if a rating exists for the given user, target and type.
     *
     * @param userId the user id
     * @param targetId the target id
     * @param targetType the target type
     * @return true if exists
     */
    boolean existsByUserIdAndTargetIdAndTargetType(Long userId, String targetId, String targetType);

    /**
     * Find rating by user, target and type.
     *
     * @param userId the user id
     * @param targetId the target id
     * @param targetType the target type
     * @return optional containing the rating
     */
    Optional<ImReplyRating> findByUserIdAndTargetIdAndTargetType(Long userId, String targetId, String targetType);

    /**
     * Count likes for a target.
     *
     * @param targetId the target id
     * @param targetType the target type
     * @return number of likes
     */
    long countLikes(String targetId, String targetType);

    /**
     * Count dislikes for a target.
     *
     * @param targetId the target id
     * @param targetType the target type
     * @return number of dislikes
     */
    long countDislikes(String targetId, String targetType);

    /**
     * Count total ratings for a target.
     *
     * @param targetId the target id
     * @param targetType the target type
     * @return number of ratings
     */
    long countRatings(String targetId, String targetType);

    /**
     * Save a new reply rating.
     *
     * @param rating the rating to save
     * @return the saved rating
     */
    ImReplyRating save(ImReplyRating rating);

    /**
     * Update an existing reply rating.
     *
     * @param rating the rating to update
     * @return the updated rating
     */
    ImReplyRating update(ImReplyRating rating);

    /**
     * Delete reply rating by id.
     *
     * @param id the rating id
     */
    void deleteById(String id);
}
