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

    void delete(String id);
}
