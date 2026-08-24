package org.flowengine.community.domain.service.oa;

import java.util.List;
import java.util.Map;

/**
 * OA会议扩展服务接口（Domain Service）
 * 包含会议签到/会议纪要/会议通知
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaMeetingExtendDomainService {

    List<Object> findSigninList(String meetingId);

    String signin(Map<String, Object> data, String userId);

    List<Object> findMinutesList(String meetingId);

    Object findMinutesDetail(String id);

    String createMinutes(Map<String, Object> data, String userId);

    void updateMinutes(String id, Map<String, Object> data, String userId);

    void publishMinutes(String id, String userId);

    void deleteMinutes(String id, String userId);

    Map<String, Object> sendMeetingNotification(Map<String, Object> data, String userId);
}
