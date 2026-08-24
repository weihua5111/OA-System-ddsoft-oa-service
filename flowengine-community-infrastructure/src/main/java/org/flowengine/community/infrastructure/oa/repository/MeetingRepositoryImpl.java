package org.flowengine.community.infrastructure.oa.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.oa.MeetingRepository;
import org.flowengine.community.domain.model.oa.meeting.MeetingAggregate;
import org.flowengine.community.infrastructure.oa.mapper.OaMeetingMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaMeetingPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 会议仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class MeetingRepositoryImpl implements MeetingRepository {

    private final OaMeetingMapper meetingMapper;

    @Override
    public Optional<MeetingAggregate> findById(String id) {
        OaMeetingPO po = meetingMapper.selectMeetingDetailById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<MeetingAggregate> findList(String keyword, String status, String roomId,
                                           String beginBeginDate, String endBeginDate,
                                           int pageNo, int pageSize) {
        return meetingMapper.selectMeetingPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page(pageNo, pageSize),
                keyword, status, roomId, beginBeginDate, endBeginDate)
            .getRecords()
            .stream().map(this::toDomain)
            .toList();
    }

    @Override
    public MeetingAggregate save(MeetingAggregate meeting) {
        OaMeetingPO po = toPO(meeting);
        if (meeting.getId() == null) {
            meetingMapper.insert(po);
        } else {
            meetingMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public void deleteById(String id) {
        meetingMapper.deleteById(id);
    }

    @Override
    public void updateStatus(String id, String status) {
        meetingMapper.updateMeetingStatus(id, status);
    }

    private MeetingAggregate toDomain(OaMeetingPO po) {
        if (po == null) return null;
        MeetingAggregate meeting = new MeetingAggregate();
        if (po.getId() != null) {
            meeting.setId(String.valueOf(po.getId()));
        }
        meeting.setTitle(po.getTitle() != null ? po.getTitle() : po.getMeetingTitle());
        meeting.setContent(po.getContent());
        meeting.setRoomId(po.getRoomId() != null ? po.getRoomId() : po.getMeetingRoomId());
        meeting.setRoomName(po.getRoomName());
        meeting.setBeginDate(po.getStartTime() != null ? po.getStartTime() : po.getBeginTime());
        meeting.setEndDate(po.getEndTime());
        meeting.setOrganizerId(po.getHostUserId() != null ? po.getHostUserId() : po.getHostId());
        meeting.setOrganizerName(po.getHostUserName() != null ? po.getHostUserName() : po.getHostName());
        meeting.setStatus(po.getStatus());
        meeting.setRemark(po.getRemark());
        meeting.setCreateBy(po.getCreateBy());
        meeting.setCreateTime(po.getCreateTime());
        meeting.setUpdateBy(po.getUpdateBy());
        meeting.setUpdateTime(po.getUpdateTime());
        meeting.setDelFlag(po.getDelFlag());
        return meeting;
    }

    private OaMeetingPO toPO(MeetingAggregate meeting) {
        if (meeting == null) return null;
        OaMeetingPO po = new OaMeetingPO();
        if (meeting.getId() != null && !meeting.getId().isEmpty()) {
            po.setId(Long.parseLong(meeting.getId()));
        }
        po.setTitle(meeting.getTitle());
        po.setContent(meeting.getContent());
        po.setRoomId(meeting.getRoomId());
        po.setRoomName(meeting.getRoomName());
        po.setStartTime(meeting.getBeginDate());
        po.setEndTime(meeting.getEndDate());
        po.setHostUserId(meeting.getOrganizerId());
        po.setHostUserName(meeting.getOrganizerName());
        po.setStatus(meeting.getStatus());
        po.setRemark(meeting.getRemark());
        po.setCreateBy(meeting.getCreateBy());
        po.setCreateTime(meeting.getCreateTime());
        po.setUpdateBy(meeting.getUpdateBy());
        po.setUpdateTime(meeting.getUpdateTime());
        po.setDelFlag(meeting.getDelFlag());
        return po;
    }
}