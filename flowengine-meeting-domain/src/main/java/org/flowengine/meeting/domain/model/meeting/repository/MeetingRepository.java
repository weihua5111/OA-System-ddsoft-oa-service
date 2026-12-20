package org.flowengine.meeting.domain.model.meeting.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.meeting.domain.model.meeting.entity.Meeting;
import org.flowengine.meeting.domain.model.meeting.query.MeetingQuery;

import java.util.List;
import java.util.Optional;

public interface MeetingRepository {

    Meeting save(Meeting meeting);

    Optional<Meeting> findById(Long id);

    List<Meeting> findByIds(List<Long> ids);

    PageResult<Meeting> selectPage(int pageNum, int pageSize, MeetingQuery query);

    /** 统计聚合一次查询取回，避免逐状态 count 造成多次往返。 */
    List<Meeting> findAllForStatistics();

    boolean existsByCode(String code);
}
