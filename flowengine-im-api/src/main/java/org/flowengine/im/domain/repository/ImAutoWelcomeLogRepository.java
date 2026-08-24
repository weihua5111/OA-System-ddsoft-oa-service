package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImAutoWelcomeLog;

import java.util.List;
import java.util.Optional;

/**
 * ImAutoWelcomeLogRepository - Welcome Message Log Repository Interface
 *
 * @author 陈伟华
 */
public interface ImAutoWelcomeLogRepository {

    /**
     * Save welcome log
     */
    ImAutoWelcomeLog save(ImAutoWelcomeLog log);

    /**
     * Find log by ID
     */
    Optional<ImAutoWelcomeLog> findById(Long logId);

    /**
     * Count welcome messages sent to user
     */
    Long countByUserId(Long userId);

    /**
     * Count welcome messages sent to user for specific welcome
     */
    Long countByUserIdAndWelcomeId(Long userId, String welcomeId);

    /**
     * Find logs by user ID
     */
    List<ImAutoWelcomeLog> findByUserId(Long userId);

    /**
     * Find logs by group ID
     */
    List<ImAutoWelcomeLog> findByGroupId(String groupId);

    /**
     * Mark log as read
     */
    void markAsRead(Long logId);
}
