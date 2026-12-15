package org.flowengine.im.domain.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.im.domain.model.aggregate.ImTopLeftCorner;
import org.flowengine.im.domain.model.value.CornerPosition;

import java.util.List;
import java.util.Optional;

/**
 * ImTopLeftCorner Repository
 *
 */
public interface ImTopLeftCornerRepository {

    /**
     * Find all top left corner configurations.
     *
     * @return list of all top left corner configurations
     */
    List<ImTopLeftCorner> findAll();

    /**
     * Find top left corner by id.
     *
     * @param id the corner id
     * @return optional containing the corner
     */
    Optional<ImTopLeftCorner> findById(String id);

    /**
     * Find by ID (Long version for infrastructure).
     *
     * @param id the corner id
     * @return optional containing the corner
     */
    Optional<ImTopLeftCorner> findById(Long id);

    /**
     * Find by user ID.
     *
     * @param userId the user id
     * @return list of corners
     */
    List<ImTopLeftCorner> findByUserId(Long userId);

    /**
     * Find active corners by user ID.
     *
     * @param userId the user id
     * @return list of active corners
     */
    List<ImTopLeftCorner> findActiveByUserId(Long userId);

    /**
     * Find by user ID with pagination.
     * M4 im I1 纯化（ADR-0006，口径照 studio B3）：Wrapper/IPage 不再进 domain，
     * 分页拼装下沉基础设施适配器；行集与总数语义不变。
     *
     * @param pageNum the page number (1-based)
     * @param pageSize the page size
     * @param userId the user id
     * @return paginated corners
     */
    PageResult<ImTopLeftCorner> findByUserIdPage(int pageNum, int pageSize, Long userId);

    /**
     * Find by user ID and position.
     *
     * @param userId the user id
     * @param position the corner position
     * @return list of corners
     */
    List<ImTopLeftCorner> findByUserIdAndPosition(Long userId, CornerPosition position);

    /**
     * Save a new top left corner configuration.
     *
     * @param corner the corner to save
     * @return the saved corner
     */
    ImTopLeftCorner save(ImTopLeftCorner corner);

    /**
     * Update an existing top left corner configuration.
     *
     * @param corner the corner to update
     * @return the updated corner
     */
    ImTopLeftCorner update(ImTopLeftCorner corner);

    /**
     * Delete top left corner by id.
     *
     * @param id the corner id
     */
    void deleteById(String id);

    /**
     * Delete top left corner by id (Long version).
     *
     * @param id the corner id
     */
    void deleteById(Long id);

    /**
     * Increment click count.
     *
     * @param id the corner id
     */
    void incrementClickCount(Long id);

    /**
     * Increment show count.
     *
     * @param id the corner id
     */
    void incrementShowCount(Long id);
}
