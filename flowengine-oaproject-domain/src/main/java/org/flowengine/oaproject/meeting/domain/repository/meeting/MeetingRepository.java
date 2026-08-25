package org.flowengine.oaproject.meeting.domain.repository.meeting;

import org.flowengine.domain.Repository;
import org.flowengine.oaproject.meeting.domain.model.meeting.Meeting;

import java.util.List;

/**
 * 会议仓储接口（领域层仅定义接口，不实现）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface MeetingRepository extends Repository<Meeting, Long> {

    List<Meeting> findByHostUserId(Long userId);

    List<Meeting> findUpcoming(int days);
}
