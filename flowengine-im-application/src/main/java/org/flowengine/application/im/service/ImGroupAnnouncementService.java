package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.AnnouncementDTO;

import java.util.List;

/**
 * 群公告服务接口
 * @author 陈伟华
 */
public interface ImGroupAnnouncementService {

    String publish(String groupId, String content);

    List<AnnouncementDTO> list(String groupId);

    AnnouncementDTO detail(String id);

    /**
     * 20261109-chenweihua：标记当前用户已读某条公告（幂等）。
     *
     * @param groupId        群ID
     * @param announcementId 公告ID
     */
    void markRead(String groupId, String announcementId);

    void delete(String id);
}
