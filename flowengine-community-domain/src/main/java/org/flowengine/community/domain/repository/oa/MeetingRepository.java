package org.flowengine.community.domain.repository.oa;

import org.flowengine.community.domain.model.oa.meeting.MeetingAggregate;

import java.util.List;
import java.util.Optional;

/**
 * 会议仓储接口
 */
public interface MeetingRepository {

    Optional<MeetingAggregate> findById(String id);

    List<MeetingAggregate> findList(String keyword, String status, String roomId, String beginBeginDate, String endBeginDate, int pageNo, int pageSize);

    MeetingAggregate save(MeetingAggregate meeting);

    void deleteById(String id);

    void updateStatus(String id, String status);
}
