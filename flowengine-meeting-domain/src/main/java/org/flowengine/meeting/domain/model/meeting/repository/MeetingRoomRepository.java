package org.flowengine.meeting.domain.model.meeting.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.meeting.domain.model.meeting.entity.MeetingRoom;
import org.flowengine.meeting.domain.model.meeting.query.RoomQuery;

import java.util.List;
import java.util.Optional;

public interface MeetingRoomRepository {

    MeetingRoom save(MeetingRoom room);

    Optional<MeetingRoom> findById(Long id);

    List<MeetingRoom> findAllEnabled();

    PageResult<MeetingRoom> selectPage(int pageNum, int pageSize, RoomQuery query);

    void logicalDeleteById(Long id);

    /** 事务内锁定会议室行（SELECT … FOR UPDATE），串行化同一会议室的冲突检测与写入。 */
    void lockById(Long id);

    /** 统计聚合一次取回全部会议室，内存过滤，禁逐状态 count。 */
    List<MeetingRoom> findAllForStatistics();
}
