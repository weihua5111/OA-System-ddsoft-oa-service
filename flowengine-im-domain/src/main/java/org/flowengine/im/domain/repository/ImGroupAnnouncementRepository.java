package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.entity.ImGroupAnnouncement;

import java.util.List;

/**
 * 群公告Repository
 */
public interface ImGroupAnnouncementRepository {

    void save(ImGroupAnnouncement announcement);

    ImGroupAnnouncement findById(String id);

    List<ImGroupAnnouncement> findByGroupId(String groupId);

    void delete(String id);
}
