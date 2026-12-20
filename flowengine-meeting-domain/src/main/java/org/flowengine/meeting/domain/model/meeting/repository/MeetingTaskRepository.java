package org.flowengine.meeting.domain.model.meeting.repository;

import org.flowengine.meeting.domain.model.meeting.entity.MeetingTask;

import java.util.List;
import java.util.Optional;

public interface MeetingTaskRepository {

    MeetingTask save(MeetingTask task);

    Optional<MeetingTask> findById(Long id);

    List<MeetingTask> findByMeetingId(Long meetingId);

    /** 统计与任务台账一次取回全部未删除任务，内存过滤，禁逐状态 count。 */
    List<MeetingTask> findAllForStatistics();
}
