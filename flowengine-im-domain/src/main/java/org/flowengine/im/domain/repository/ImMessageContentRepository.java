package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImMessageContent;

import java.util.List;
import java.util.Optional;

/**
 * ImMessageContent Repository
 *
 * @author 陈伟华
 */
public interface ImMessageContentRepository {

    /**
     * Find message content by id.
     *
     * @param id the message id
     * @return optional containing the content
     */
    Optional<ImMessageContent> findById(String id);

    /**
     * Search message content by keyword.
     *
     * @param keyword the search keyword
     * @param toUserId the recipient user id
     * @param type the message type
     * @param limit max results
     * @return list of matching messages
     */
    List<ImMessageContent> searchByKeyword(String keyword, String toUserId, String type, int limit);

    /**
     * Save a new message content.
     *
     * @param content the content to save
     * @return the saved content
     */
    ImMessageContent save(ImMessageContent content);

    /**
     * Update an existing message content.
     *
     * @param content the content to update
     * @return the updated content
     */
    ImMessageContent update(ImMessageContent content);
}
