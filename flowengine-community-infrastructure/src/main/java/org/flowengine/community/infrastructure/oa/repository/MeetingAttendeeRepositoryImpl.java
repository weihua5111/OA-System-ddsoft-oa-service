package org.flowengine.community.infrastructure.oa.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.oa.MeetingAttendeeRepository;
import org.flowengine.community.domain.model.oa.meeting.MeetingAttendee;
import org.flowengine.community.infrastructure.oa.persistence.OaMeetingPersonPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 会议参与者仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class MeetingAttendeeRepositoryImpl implements MeetingAttendeeRepository {

    private final BaseMapper<OaMeetingPersonPO> personMapper;

    @Override
    public Optional<MeetingAttendee> findById(String id) {
        OaMeetingPersonPO po = personMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<MeetingAttendee> findByMeetingId(String meetingId) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<OaMeetingPersonPO>()
            .eq(OaMeetingPersonPO::getMeetingId, meetingId)
            .orderByAsc(OaMeetingPersonPO::getSort);
        return personMapper.selectList(wrapper).stream()
            .map(this::toDomain)
            .toList();
    }

    @Override
    public List<MeetingAttendee> findByUserId(String userId) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<OaMeetingPersonPO>()
            .eq(OaMeetingPersonPO::getUserId, userId);
        return personMapper.selectList(wrapper).stream()
            .map(this::toDomain)
            .toList();
    }

    @Override
    public Optional<MeetingAttendee> findByMeetingAndUser(String meetingId, String userId) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<OaMeetingPersonPO>()
            .eq(OaMeetingPersonPO::getMeetingId, meetingId)
            .eq(OaMeetingPersonPO::getUserId, userId);
        OaMeetingPersonPO po = personMapper.selectOne(wrapper);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public MeetingAttendee save(MeetingAttendee attendee) {
        OaMeetingPersonPO po = toPO(attendee);
        if (attendee.getId() == null || attendee.getId().isEmpty()) {
            personMapper.insert(po);
        } else {
            personMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public void deleteById(String id) {
        personMapper.deleteById(id);
    }

    @Override
    public int upsertAttendee(String meetingId, String userId, String type, String joinFlag, String memo) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<OaMeetingPersonPO>()
            .eq(OaMeetingPersonPO::getMeetingId, meetingId)
            .eq(OaMeetingPersonPO::getUserId, userId);
        OaMeetingPersonPO existPO = personMapper.selectOne(wrapper);

        if (existPO != null) {
            existPO.setAttendStatus(joinFlag);
            personMapper.updateById(existPO);
            return 1;
        } else {
            OaMeetingPersonPO newPO = new OaMeetingPersonPO();
            newPO.setMeetingId(meetingId);
            newPO.setUserId(userId);
            newPO.setAttendStatus(joinFlag);
            personMapper.insert(newPO);
            return 1;
        }
    }

    @Override
    public List<MeetingAttendee> findByDeptId(String deptId) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<OaMeetingPersonPO>()
            .eq(OaMeetingPersonPO::getUserDept, deptId);
        return personMapper.selectList(wrapper).stream()
            .map(this::toDomain)
            .toList();
    }

    @Override
    public int upsertAttendeeDept(String meetingId, String deptId, String memo) {
        return 0;
    }

    private MeetingAttendee toDomain(OaMeetingPersonPO po) {
        if (po == null) return null;
        MeetingAttendee attendee = new MeetingAttendee();
        if (po.getId() != null) {
            attendee.setId(String.valueOf(po.getId()));
        }
        attendee.setMeetingId(po.getMeetingId());
        attendee.setUserId(po.getUserId());
        attendee.setUserName(po.getUserName());
        attendee.setDeptName(po.getUserDept());
        attendee.setAttendStatus(po.getAttendStatus());
        attendee.setSignTime(po.getSignTime());
        attendee.setSort(po.getSort());
        attendee.setCreateBy(po.getCreateBy());
        attendee.setCreateTime(po.getCreateTime());
        attendee.setUpdateBy(po.getUpdateBy());
        attendee.setUpdateTime(po.getUpdateTime());
        return attendee;
    }

    private OaMeetingPersonPO toPO(MeetingAttendee attendee) {
        if (attendee == null) return null;
        OaMeetingPersonPO po = new OaMeetingPersonPO();
        if (attendee.getId() != null && !attendee.getId().isEmpty()) {
            po.setId(Long.parseLong(attendee.getId()));
        }
        po.setMeetingId(attendee.getMeetingId());
        po.setUserId(attendee.getUserId());
        po.setUserName(attendee.getUserName());
        po.setUserDept(attendee.getDeptName());
        po.setAttendStatus(attendee.getAttendStatus());
        po.setSignTime(attendee.getSignTime());
        po.setSort(attendee.getSort());
        po.setCreateBy(attendee.getCreateBy());
        po.setCreateTime(attendee.getCreateTime());
        po.setUpdateBy(attendee.getUpdateBy());
        po.setUpdateTime(attendee.getUpdateTime());
        return po;
    }
}