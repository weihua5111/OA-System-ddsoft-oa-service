package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.CommunityActivity;
import org.flowengine.community.domain.model.community.aggregate.CommunityActivityRegistration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** CommunityActivityRepository（domain 端口）。 */
public interface CommunityActivityRepository {

    List<Map<String, Object>> selectActivityList(String keyword, String status, int offset, int limit);
    int selectActivityListCount(String keyword, String status);
    List<Map<String, Object>> selectByUserId(String userId, int offset, int limit);
    int selectCountByUserId(String userId);
    int incrementParticipants(String activityId);
    List<CommunityActivityRegistration> selectByActivityId(Long activityId);
    List<CommunityActivityRegistration> selectByUserId(String userId);
    CommunityActivityRegistration selectByActivityIdAndUserId(Long activityId, String userId);
    int countByActivityId(Long activityId);

    // ===== 实体级通用持久化能力（由 infrastructure 适配器实现） =====
    CommunityActivity selectActivityById(Long id);
    int insertActivity(CommunityActivity entity);
    int insertRegistration(CommunityActivityRegistration entity);
}
