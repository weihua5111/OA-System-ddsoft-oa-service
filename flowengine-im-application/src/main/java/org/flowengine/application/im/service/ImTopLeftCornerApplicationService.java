package org.flowengine.application.im.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.im.domain.model.aggregate.ImTopLeftCorner;

import java.util.List;

/**
 * ImTopLeftCorner Application Service Interface
 * <p>
 * DDD Application Layer:
 * - Orchestrates domain operations
 * - Transaction boundaries
 * - No domain logic here
 *
 * @author 陈伟华
 */
public interface ImTopLeftCornerApplicationService {

    /**
     * Get all corners for current user
     */
    List<ImTopLeftCorner> getMyCorners(Long userId);

    /**
     * Get corner by ID
     */
    ImTopLeftCorner getById(Long id);

    /**
     * Get active corners for current user
     */
    List<ImTopLeftCorner> getActiveCorners(Long userId);

    /**
     * Get corners with pagination
     */
    IPage<ImTopLeftCorner> getCornersPage(Long userId, int page, int size);

    /**
     * Create corner
     */
    ImTopLeftCorner create(ImTopLeftCorner corner, String userId);

    /**
     * Update corner
     */
    ImTopLeftCorner update(ImTopLeftCorner corner, String userId);

    /**
     * Delete corner
     */
    void delete(Long id, String userId);

    /**
     * Enable corner
     */
    void enable(Long id, String userId);

    /**
     * Disable corner
     */
    void disable(Long id, String userId);

    /**
     * Record click (atomic increment)
     */
    void recordClick(Long id);
}
