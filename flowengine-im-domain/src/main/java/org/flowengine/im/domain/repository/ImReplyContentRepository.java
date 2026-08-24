package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImReplyContent;

import java.util.List;
import java.util.Optional;

/**
 * ImReplyContent Repository
 *
 * @author 陈伟华
 */
public interface ImReplyContentRepository {

    /**
     * Find reply content by id.
     *
     * @param id the content id
     * @return optional containing the content
     */
    Optional<ImReplyContent> findById(String id);

    /**
     * Find top rated reply contents for a target.
     *
     * @param targetId the target id
     * @param targetType the target type
     * @param limit max results
     * @return list of top rated contents
     */
    List<ImReplyContent> findTopRated(String targetId, String targetType, int limit);

    /**
     * Find all reply contents by assistant id.
     *
     * @param assistantId the assistant id
     * @return list of reply contents
     */
    List<ImReplyContent> findByAssistantId(String assistantId);

    /**
     * Save a new reply content.
     *
     * @param content the content to save
     * @return the saved content
     */
    ImReplyContent save(ImReplyContent content);

    /**
     * Update an existing reply content.
     *
     * @param content the content to update
     * @return the updated content
     */
    ImReplyContent update(ImReplyContent content);

    /**
     * Mark a reply content as hotspot.
     *
     * @param contentId the content id
     */
    void markAsHotspot(String contentId);
}
